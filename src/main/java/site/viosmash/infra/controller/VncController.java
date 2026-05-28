package site.viosmash.infra.controller;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import site.viosmash.infra.dto.response.CommonResult;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.service.VirtualMachineService;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.Status;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/vnc")
public class VncController {

    private final VirtualMachineService virtualMachineService;

    private final Util util;

    @GetMapping("/v1/validate")
    public ResponseEntity<CommonResult<?>> validateToken(@RequestParam("token") String token, HttpServletResponse resp) {
        try {
            String userId = null;
            String serverId = util.validateVM(token, userId).getServerId();
            String ip = util.validateServer(serverId, Status.ACTIVE.getValue()).getIp();

            resp.setHeader("X-Backend-Host", ip + ":6080");
            return ResponseEntity.ok().build();
        }
        catch (Exception e) {
            return ResponseEntity.status(403).build();
        }
    }
}
