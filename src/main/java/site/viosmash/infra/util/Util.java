package site.viosmash.infra.util;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.entity.User;
import site.viosmash.infra.entity.VirtualMachine;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;

import java.lang.reflect.Constructor;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class Util {

    private static final String[] IP_HEADERS = {
            "X-Forwarded-For",
            "X-Real-IP",
            "Proxy-Client-IP",
            "WL-Proxy-Client-IP",
            "CF-Connecting-IP" // Cloudflare
    };

    private static final Pattern BOT = Pattern.compile("bot|crawler|spider|slurp|curl|wget|postman|headless", Pattern.CASE_INSENSITIVE);

    private static final Pattern TABLET = Pattern.compile("iPad|Tablet|Nexus 7|Nexus 10|SM-T", Pattern.CASE_INSENSITIVE);

    private static final Pattern MOBILE = Pattern.compile("Mobile|iPhone|Windows Phone|BlackBerry", Pattern.CASE_INSENSITIVE);

    private final VirtualMachineRepository virtualMachineRepository;

    private final ServerRepository serverRepository;

    public User getUser() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if (principal instanceof User) {
            return (User) principal;
        }
        throw new IllegalArgumentException("Thông tin đăng nhập của người dùng hiện tại đang có vấn để");
    }

    public <T> T copy(Object source, Class<T> targetClass) {
        try {
            Constructor<T> constructor = targetClass.getConstructor();
            T targetObject = constructor.newInstance();
            BeanUtils.copyProperties(source, targetObject);
            return targetObject;
        } catch (Exception e) {
            return null;
        }
    }

    public VirtualMachine validateVM(String vmId, String userId) {
        VirtualMachine virtualMachine = this.virtualMachineRepository.findById(vmId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy máy ảo với id: " + vmId));

        if (userId != null && !userId.isEmpty()) {
            if (!virtualMachine.getCreatedUser().equals(userId)) {
                throw new IllegalArgumentException("Không tìm thấy máy ảo với id: " + vmId);
            }
        }
        return virtualMachine;
    }

    public Server validateServer(String id, Integer status) {
        return serverRepository.findById(id, status)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy server với id: " + id));
    }

    public List<String> getUsableIpsInRange(String cidr, String startIp, String endIp) throws UnknownHostException {

        String[] parts = cidr.split("/");

        if (parts.length != 2) {
            throw new IllegalArgumentException("CIDR format invalid it must be like this: IP/prefix - 192.168.10.0/24");
        }

        int subnetInt = ipToInt(parts[0]);
        int mask = prefixToMask(Integer.parseInt(parts[1]));

        int network = subnetInt & mask;
        int broadcast = network | ~mask;

        int startInt = ipToInt(startIp);
        int endInt = ipToInt(endIp);

        List<String> result = new ArrayList<>();

        for (int ip = network + 1; ip < broadcast; ip++) { // skip network and broadcast
            if (ip >= startInt && ip <= endInt) {
                result.add(intToIp(ip));
            }
        }

        return result;
    }

    public int ipToInt(String ip) throws UnknownHostException {
        InetAddress inet = InetAddress.getByName(ip);
        byte[] bytes = inet.getAddress();
        int result = 0;
        for (byte b : bytes) {
            result = (result << 8) | (b & 0xFF);
        }
        return result;
    }

    public String intToIp(int ip) {
        return String.format("%d.%d.%d.%d",
                (ip >> 24) & 0xFF,
                (ip >> 16) & 0xFF,
                (ip >> 8) & 0xFF,
                ip & 0xFF);
    }

    public int prefixToMask(int prefix) {
        return (int) (0xFFFFFFFFL << (32 - prefix));
    }

    public String randomMacAddress() {
        Random rand = new Random();
        byte[] macAddr = new byte[6];

        rand.nextBytes(macAddr);

        macAddr[0] = (byte) (macAddr[0] & (byte) 254);
        macAddr[0] = (byte) (macAddr[0] | (byte) 2);


        StringBuilder mac = new StringBuilder();
        for (int i = 0; i < macAddr.length; i++) {
            mac.append(String.format("%02X%s", macAddr[i], (i < macAddr.length - 1) ? ":" : ""));
        }

        return mac.toString();
    }

    public String getIpAddress(HttpServletRequest request) {
        if (request == null) {
            return null;
        }

        for (String header : IP_HEADERS) {
            String value = request.getHeader(header);
            if (value != null && !value.isBlank() && !"unknown".equalsIgnoreCase(value)) {
                return value.split(",")[0].trim();
            }
        }

        return request.getRemoteAddr();
    }

    public String resolveDeviceType(String ua) {
        if (ua == null || ua.isBlank()) {
            return "UNKNOWN";
        }

        if (BOT.matcher(ua).find()) {
            return "BOT";
        }

        if (TABLET.matcher(ua).find()) {
            return "TABLET";
        }

        if (MOBILE.matcher(ua).find() || ua.contains("Android")) {
            return "MOBILE";
        }
        return "DESKTOP";
    }

    public String resolveOs(String ua) {
        if (ua == null || ua.isBlank()) {
            return "UNKNOWN";
        }
        if (ua.contains("Windows NT 10.0")) return "Windows 10/11";

        if (ua.contains("Windows NT")) return "Windows";

        if (ua.contains("Mac OS X") || ua.contains("Macintosh")) return "macOS";

        if (ua.contains("Android")) return "Android";

        if (ua.contains("iPhone") || ua.contains("iPad") || ua.contains("iOS")) return "iOS";

        if (ua.contains("Linux")) return "Linux";

        return "UNKNOWN";
    }

    public String resolveBrowser(String ua) {
        if (ua == null || ua.isBlank()) {
            return "UNKNOWN";
        }
        if (ua.contains("Edg/") || ua.contains("Edge/")) return "Edge";

        if (ua.contains("OPR/") || ua.contains("Opera")) return "Opera";

        if (ua.contains("Chrome/") && !ua.contains("Chromium")) return "Chrome";

        if (ua.contains("Firefox/")) return "Firefox";

        if (ua.contains("Safari/") && !ua.contains("Chrome")) return "Safari";

        return "UNKNOWN";
    }
}
