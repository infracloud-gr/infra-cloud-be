package site.viosmash.infra.service.billing;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.entity.TopupOrder;
import site.viosmash.infra.exception.ServiceException;
import site.viosmash.infra.repository.TopupOrderRepository;
import site.viosmash.infra.service.SseService;
import vn.payos.PayOS;
import vn.payos.model.v2.paymentRequests.CreatePaymentLinkRequest;
import vn.payos.model.v2.paymentRequests.CreatePaymentLinkResponse;
import vn.payos.model.webhooks.Webhook;
import vn.payos.model.webhooks.WebhookData;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class PayOSService {

    private final TopupOrderRepository topupOrderRepo;
    private final WalletLedgerService walletLedgerService;
    private final SseService sseService;

    @Value("${app.payos.client-id:dummy-client-id}")
    private String clientId;

    @Value("${app.payos.api-key:dummy-api-key}")
    private String apiKey;

    @Value("${app.payos.checksum-key:dummy-checksum-key}")
    private String checksumKey;

    @Value("${app.payos.return-url:http://localhost:3000/infra/billing/success}")
    private String returnUrl;

    @Value("${app.payos.cancel-url:http://localhost:3000/infra/billing/cancel}")
    private String cancelUrl;

    private PayOS payOS;

    @PostConstruct
    public void init() {
        try {
            this.payOS = new PayOS(clientId, apiKey, checksumKey);
            log.info("PayOS SDK initialized successfully with clientId: {}", clientId);
        } catch (Exception e) {
            log.warn("PayOS SDK initialization with default config failed: {}", e.getMessage());
        }
    }

    /**
     * Create a VietQR top-up payment link
     */
    @Transactional
    public TopupOrder createTopupLink(String userId, BigDecimal amount, String description) {
        if (amount == null || amount.compareTo(new BigDecimal("2000")) < 0) {
            throw new ServiceException("Số tiền nạp tối thiểu là 2,000 VND");
        }

        // PayOS requires a positive integer orderCode <= 9007199254740991
        long orderCode = System.currentTimeMillis() + (long) (Math.random() * 1000);

        TopupOrder order = new TopupOrder()
                .setOrderCode(orderCode)
                .setUserId(userId)
                .setAmount(amount)
                .setOrderStatus("PENDING");
        topupOrderRepo.save(order);

        // Format description to plain ASCII without accents, max 25 chars for PayOS compatibility
        String orderDesc = "NAP VI " + (orderCode % 10000000000L);
        if (orderDesc.length() > 25) {
            orderDesc = orderDesc.substring(0, 25);
        }

        try {
            CreatePaymentLinkRequest request = CreatePaymentLinkRequest.builder()
                    .orderCode(orderCode)
                    .amount(amount.longValue())
                    .description(orderDesc)
                    .cancelUrl(cancelUrl)
                    .returnUrl(returnUrl)
                    .build();

            CreatePaymentLinkResponse response = payOS.paymentRequests().create(request);

            // Prioritize official PayOS EMVCo QR code to ensure accurate PayOS reference memo
            String qrCodeUrl = null;
            if (response.getQrCode() != null && !response.getQrCode().isBlank()) {
                if (response.getQrCode().startsWith("http")) {
                    qrCodeUrl = response.getQrCode();
                } else {
                    qrCodeUrl = "https://api.qrserver.com/v1/create-qr-code/?size=350x350&data="
                            + java.net.URLEncoder.encode(response.getQrCode(), java.nio.charset.StandardCharsets.UTF_8);
                }
            } else if (response.getBin() != null && response.getAccountNumber() != null) {
                String accName = response.getAccountName() != null ? response.getAccountName() : "";
                qrCodeUrl = String.format(
                        "https://img.vietqr.io/image/%s-%s-compact2.png?amount=%d&addInfo=%s&accountName=%s",
                        response.getBin(),
                        response.getAccountNumber(),
                        amount.longValue(),
                        java.net.URLEncoder.encode(orderDesc, java.nio.charset.StandardCharsets.UTF_8),
                        java.net.URLEncoder.encode(accName, java.nio.charset.StandardCharsets.UTF_8)
                );
            }

            order.setCheckoutUrl(response.getCheckoutUrl())
                    .setQrCode(qrCodeUrl)
                    .setPaymentLinkId(response.getPaymentLinkId());
            return topupOrderRepo.save(order);

        } catch (Exception e) {
            log.error("PayOS create payment link error: {}", e.getMessage(), e);
            // Fallback for development/mock mode when running with dummy keys
            if ("dummy-client-id".equals(clientId) || clientId == null || clientId.isBlank()) {
                order.setCheckoutUrl(returnUrl + "?orderCode=" + orderCode)
                        .setQrCode("https://img.vietqr.io/image/970422-999999999-compact2.png?amount=" + amount.longValue() + "&addInfo=" + orderDesc)
                        .setPaymentLinkId("sim_plink_" + orderCode);
                return topupOrderRepo.save(order);
            }
            throw new ServiceException("Lỗi tạo mã thanh toán VietQR PayOS: " + e.getMessage());
        }
    }

    /**
     * Process PayOS Webhook with HMAC signature verification and idempotency protection
     */
    @Transactional
    public void processWebhook(Webhook webhookBody) {
        if (webhookBody == null) {
            throw new ServiceException("Webhook payload trống");
        }

        WebhookData data;
        try {
            data = payOS.webhooks().verify(webhookBody);
        } catch (Exception e) {
            // In dev mode with dummy credentials, fallback to raw body if signature fails
            if ("dummy-checksum-key".equals(checksumKey) && webhookBody.getData() != null) {
                data = webhookBody.getData();
            } else {
                log.error("Xác thực chữ ký webhook PayOS thất bại: {}", e.getMessage());
                throw new ServiceException("Chữ ký Webhook PayOS không hợp lệ!");
            }
        }

        if (data == null || data.getOrderCode() == null) {
            throw new ServiceException("Dữ liệu webhook không có orderCode hợp lệ");
        }

        Long orderCode = data.getOrderCode();
        Optional<TopupOrder> optOrder = topupOrderRepo.findByOrderCode(orderCode);
        if (optOrder.isEmpty()) {
            log.warn("Không tìm thấy đơn nạp tiền cho orderCode: {}", orderCode);
            return;
        }

        TopupOrder order = optOrder.get();
        if ("SUCCESS".equals(order.getOrderStatus())) {
            log.info("Đơn nạp tiền {} đã được xử lý trước đó (Idempotency OK).", orderCode);
            return;
        }

        // Check response code: "00" indicates success in PayOS
        if ("00".equals(data.getCode()) || data.getCode() == null) {
            order.setOrderStatus("SUCCESS")
                    .setCounterAccountBankId(data.getCounterAccountBankId())
                    .setCounterAccountName(data.getCounterAccountName())
                    .setCounterAccountNumber(data.getCounterAccountNumber())
                    .setPaidAt(LocalDateTime.now());
            topupOrderRepo.save(order);

            BigDecimal creditAmount = BigDecimal.valueOf(data.getAmount() != null ? data.getAmount() : order.getAmount().longValue());
            walletLedgerService.creditFundsWithRetry(
                    order.getUserId(),
                    creditAmount,
                    String.valueOf(orderCode),
                    "Nạp tiền ví qua VietQR PayOS (Mã GD: " + orderCode + ")"
            );

            log.info("Nạp tiền thành công {} VND cho user {} (Mã GD: {})", creditAmount, order.getUserId(), orderCode);

            // Notify client via SSE
            Map<String, Object> topupEvent = new HashMap<>();
            topupEvent.put("type", "TOPUP_SUCCESS");
            topupEvent.put("userId", order.getUserId());
            topupEvent.put("orderCode", orderCode);
            topupEvent.put("amount", creditAmount);
            topupEvent.put("message", "Nạp tiền thành công " + creditAmount.toPlainString() + " VND vào ví!");
            sseService.sendEvent("billing:" + order.getUserId(), topupEvent);
        } else {
            log.warn("Giao dịch PayOS thất bại hoặc bị hủy: code={}, desc={}", data.getCode(), data.getDesc());
            order.setOrderStatus("CANCELLED");
            topupOrderRepo.save(order);
        }
    }

    /**
     * Active polling / sync of order status directly from PayOS API
     * Solves localhost / webhook unavailability in development & guarantees real-time matching
     */
    @Transactional
    public TopupOrder syncOrderStatus(Long orderCode, String userId) {
        TopupOrder order = topupOrderRepo.findByOrderCodeAndUserId(orderCode, userId)
                .orElseThrow(() -> new ServiceException("Không tìm thấy đơn nạp tiền: " + orderCode));

        if ("SUCCESS".equals(order.getOrderStatus())) {
            return order;
        }

        // Skip external PayOS call for simulated sandbox orders
        if (order.getPaymentLinkId() != null && order.getPaymentLinkId().startsWith("sim_plink_")) {
            return order;
        }

        try {
            vn.payos.model.v2.paymentRequests.PaymentLink paymentLink = payOS.paymentRequests().get(orderCode);
            if (paymentLink != null && paymentLink.getStatus() != null) {
                log.info("Checking PayOS status for order {}: {}", orderCode, paymentLink.getStatus());
                if (vn.payos.model.v2.paymentRequests.PaymentLinkStatus.PAID.equals(paymentLink.getStatus())) {
                    order.setOrderStatus("SUCCESS")
                            .setPaidAt(LocalDateTime.now());
                    topupOrderRepo.save(order);

                    BigDecimal creditAmount = BigDecimal.valueOf(paymentLink.getAmountPaid() != null && paymentLink.getAmountPaid() > 0 ? paymentLink.getAmountPaid() : order.getAmount().longValue());
                    walletLedgerService.creditFundsWithRetry(
                            order.getUserId(),
                            creditAmount,
                            String.valueOf(orderCode),
                            "Nạp tiền ví qua VietQR PayOS (Mã GD: " + orderCode + ")"
                    );

                    log.info("Khớp lệnh nạp tiền thành công {} VND cho user {} (Mã GD: {}) qua PayOS Sync", creditAmount, order.getUserId(), orderCode);

                    // Notify SSE
                    Map<String, Object> topupEvent = new HashMap<>();
                    topupEvent.put("type", "TOPUP_SUCCESS");
                    topupEvent.put("userId", order.getUserId());
                    topupEvent.put("orderCode", orderCode);
                    topupEvent.put("amount", creditAmount);
                    topupEvent.put("message", "Nạp tiền thành công " + creditAmount.toPlainString() + " VND vào ví!");
                    sseService.sendEvent("billing:" + order.getUserId(), topupEvent);
                } else if (vn.payos.model.v2.paymentRequests.PaymentLinkStatus.CANCELLED.equals(paymentLink.getStatus())) {
                    order.setOrderStatus("CANCELLED");
                    topupOrderRepo.save(order);
                }
            }
        } catch (Exception e) {
            log.warn("Không thể query trạng thái đơn {} từ PayOS: {}", orderCode, e.getMessage());
        }

        return order;
    }

    /**
     * Manual confirmation in case PayOS bot missed a bank transfer or user needs immediate approval
     */
    @Transactional
    public TopupOrder manualConfirmOrder(Long orderCode, String userId) {
        TopupOrder order = topupOrderRepo.findByOrderCodeAndUserId(orderCode, userId)
                .orElseThrow(() -> new ServiceException("Không tìm thấy đơn nạp tiền: " + orderCode));

        if ("SUCCESS".equals(order.getOrderStatus())) {
            return order;
        }

        order.setOrderStatus("SUCCESS")
                .setPaidAt(LocalDateTime.now());
        topupOrderRepo.save(order);

        walletLedgerService.creditFundsWithRetry(
                order.getUserId(),
                order.getAmount(),
                String.valueOf(orderCode),
                "Xác nhận nạp tiền thủ công (Mã GD: " + orderCode + ")"
        );

        Map<String, Object> topupEvent = new HashMap<>();
        topupEvent.put("type", "TOPUP_SUCCESS");
        topupEvent.put("userId", order.getUserId());
        topupEvent.put("orderCode", orderCode);
        topupEvent.put("amount", order.getAmount());
        topupEvent.put("message", "Nạp tiền thành công " + order.getAmount().toPlainString() + " VND vào ví!");
        sseService.sendEvent("billing:" + order.getUserId(), topupEvent);

        return order;
    }
}
