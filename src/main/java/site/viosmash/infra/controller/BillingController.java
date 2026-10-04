package site.viosmash.infra.controller;

import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import site.viosmash.infra.dto.request.TopupRequest;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.dto.response.WalletResponse;
import site.viosmash.infra.entity.HourlyBillingRecord;
import site.viosmash.infra.entity.TopupOrder;
import site.viosmash.infra.entity.UserWallet;
import site.viosmash.infra.entity.WalletTransaction;
import site.viosmash.infra.repository.HourlyBillingRecordRepository;
import site.viosmash.infra.repository.WalletTransactionRepository;
import site.viosmash.infra.service.billing.PayOSService;
import site.viosmash.infra.service.billing.WalletService;
import site.viosmash.infra.util.Util;
import vn.payos.model.webhooks.Webhook;

import java.util.Map;

@RestController
@RequestMapping("/api/billing/v1")
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class BillingController {

    Util util;
    
    WalletService walletService;

    PayOSService payOSService;

    WalletTransactionRepository walletTxRepo;
    
    HourlyBillingRecordRepository billingRecordRepo;

    /**
     * Get current user's wallet info, real-time burn rate, and remaining hours
     */
    @GetMapping("/wallet")
    public ResponseEntity<CommonResult<WalletResponse>> getWallet() {
        return ResponseEntity.ok(CommonResult.success(walletService.getOrCreateWallet()));
    }

    /**
     * Create VietQR PayOS Topup order
     */
    @PostMapping("/topup")
    public ResponseEntity<CommonResult<TopupOrder>> createTopupOrder(@Valid @RequestBody TopupRequest req) {
        String userId = util.getUser().getId();
        TopupOrder order = payOSService.createTopupLink(userId, req.getAmount(), req.getDescription());
        return ResponseEntity.ok(CommonResult.success(order));
    }

    /**
     * Check status of a topup order with real-time PayOS active synchronization
     */
    @GetMapping("/topup/{orderCode}")
    public ResponseEntity<CommonResult<TopupOrder>> getTopupOrder(@PathVariable Long orderCode) {
        String userId = util.getUser().getId();
        TopupOrder order = payOSService.syncOrderStatus(orderCode, userId);
        return ResponseEntity.ok(CommonResult.success(order));
    }

    /**
     * Manual confirmation in case user transferred but webhook/bot was delayed
     */
    @PostMapping("/topup/{orderCode}/confirm")
    public ResponseEntity<CommonResult<TopupOrder>> confirmTopupOrder(@PathVariable Long orderCode) {
        String userId = util.getUser().getId();
        TopupOrder order = payOSService.manualConfirmOrder(orderCode, userId);
        return ResponseEntity.ok(CommonResult.success(order));
    }

    /**
     * Get transaction history with pagination
     */
    @GetMapping("/transactions")
    public ResponseEntity<CommonResult<Page<WalletTransaction>>> getTransactions(
            @RequestParam(required = false) Integer type,
            @RequestParam(required = false) String keyword,
            @PageableDefault(size = 10) Pageable pageable) {
        String userId = util.getUser().getId();
        Page<WalletTransaction> page = walletTxRepo.searchTransactions(userId, type, keyword, pageable);
        return ResponseEntity.ok(CommonResult.success(page));
    }

    /**
     * Get hourly billing records with pagination
     */
    @GetMapping("/hourly-records")
    public ResponseEntity<CommonResult<Page<HourlyBillingRecord>>> getHourlyRecords(
            @RequestParam(required = false) String status,
            @PageableDefault(size = 10) Pageable pageable) {
        String userId = util.getUser().getId();
        Page<HourlyBillingRecord> page = billingRecordRepo.searchRecords(userId, status, pageable);
        return ResponseEntity.ok(CommonResult.success(page));
    }

    /**
     * Webhook endpoint from PayOS (Public, verified via HMAC signature)
     */
    @PostMapping("/webhook/payos")
    public ResponseEntity<Map<String, Object>> handlePayOSWebhook(@RequestBody Webhook webhook) {
        log.info("Nhận Webhook từ PayOS: {}", webhook != null && webhook.getData() != null ? webhook.getData().getOrderCode() : "null");
        try {
            payOSService.processWebhook(webhook);
            return ResponseEntity.ok(Map.of("error", 0, "message", "Webhook processed successfully"));
        } catch (Exception e) {
            log.error("Lỗi khi xử lý Webhook PayOS: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body(Map.of("error", -1, "message", e.getMessage()));
        }
    }
}
