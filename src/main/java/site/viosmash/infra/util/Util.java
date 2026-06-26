package site.viosmash.infra.util;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import site.viosmash.infra.entity.Server;
import site.viosmash.infra.entity.User;
import site.viosmash.infra.entity.VirtualMachine;
import site.viosmash.infra.repository.ServerRepository;
import site.viosmash.infra.repository.UserRepository;
import site.viosmash.infra.repository.VirtualMachineRepository;
import site.viosmash.infra.util.enums.Status;

import java.lang.reflect.Constructor;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@Component
@RequiredArgsConstructor
public class Util {

    private final UserRepository userRepository;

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

        if(parts.length != 2) {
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

    public static int ipToInt(String ip) throws UnknownHostException {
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

        macAddr[0] = (byte)(macAddr[0] & (byte)254);
        macAddr[0] = (byte)(macAddr[0] | (byte)2);


        StringBuilder mac = new StringBuilder();
        for (int i = 0; i < macAddr.length; i++) {
            mac.append(String.format("%02X%s", macAddr[i], (i < macAddr.length - 1) ? ":" : ""));
        }

        return mac.toString();
    }
}
