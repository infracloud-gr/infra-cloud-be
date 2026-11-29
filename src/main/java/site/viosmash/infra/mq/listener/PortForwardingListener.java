package site.viosmash.infra.mq.listener;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.dto.request.CloudflareRequest;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.*;
import site.viosmash.infra.mq.event.PortForwardingEvent;
import site.viosmash.infra.repository.*;
import site.viosmash.infra.service.CloudflareService;
import site.viosmash.infra.service.FirewallApplyRuleService;
import site.viosmash.infra.service.PortForwardingService;
import site.viosmash.infra.service.SshService;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.*;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@RequiredArgsConstructor
@Component
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PortForwardingListener {

    RouterRepository routerRepository;

    PortRepository portRepository;

    ServerRepository serverRepository;

    SshService sshService;

    PortForwardingRepository portForwardingRepository;

    VirtualMachineRepository virtualMachineRepository;

    Util util;

    CloudflareService cloudflareService;

    FirewallApplyRuleService firewallApplyRuleService;

    SubnetRepository subnetRepository;

    @Value("${app.cloudflare.domain}")
    @NonFinal
    String appDomain;

    @Async("taskExecutor")
    @TransactionalEventListener
    @EventListener
    public void add(PortForwardingEvent event) {
        PortForwarding portForwarding = this.portForwardingRepository
                .findById(event.getPortForwardingId())
                .orElseThrow(() -> new IllegalArgumentException("not found port forwarding with id: " + event.getPortForwardingId()));

        VirtualMachineResponse vm = virtualMachineRepository
                .findOneById(portForwarding.getVmId())
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + portForwarding.getVmId()));

        if (event.getIsDelete() == 1) {
            deletePortForwarding(vm, portForwarding);
            this.portForwardingRepository.delete(portForwarding);
        } else {
            execute(vm, portForwarding);
            this.portForwardingRepository.save(portForwarding);
            this.firewallApplyRuleService.syncGatewayRulesForVm(vm);
        }
    }

    private void execute(VirtualMachineResponse vm, PortForwarding portForwarding) {
        InputStream localScriptStream = PortForwardingService.class
                .getClassLoader()
                .getResourceAsStream(Constant.PORT_FORWARDING_SCRIPT);

        Router router = this.routerRepository.findBySubnetId(vm.getSubnetId()).orElseThrow(() -> new IllegalArgumentException("not found router by subnet id: " + vm.getSubnetId()));

        Port port = portRepository.findOneByKeyword(
                        null, null, null, null,
                        DeviceType.ROUTER.getValue(), router.getId(), PortType.NAT.getValue(), null, null)
                .orElseThrow(() -> new IllegalArgumentException("Nat chưa được cài đặt, vui lòng cài đặt trước"));

        Port forwadingPort = this.portRepository.findById(Constant.PORT_FORWARDING_ID)
                .orElseThrow(() -> new IllegalArgumentException("not found port forwarding ip"));
        Subnet subnet = subnetRepository.findById(forwadingPort.getSubnetId()).orElseThrow(() -> new IllegalArgumentException("not found subnet id: " + forwadingPort.getSubnetId()));

        Server externalRouter = this.serverRepository.findAllByKeyword(
                        ServerType.ROUTER.getValue(),
                        null,
                        Status.ACTIVE.getValue())
                .stream()
                .findAny()
                .orElseThrow(() -> new IllegalArgumentException("not found external router"));

        String command = String.format("""
                        iptables -t nat -D PREROUTING -p tcp --dport %1$d -j DNAT --to-destination %2$s:%1$d 2>/dev/null
                        iptables -D FORWARD -p tcp -d %2$s --dport %1$d -j ACCEPT 2>/dev/null
                        
                        # Thêm rule mới
                        iptables -t nat -A PREROUTING -p tcp --dport %1$d -j DNAT --to-destination %2$s:%1$d
                        iptables -A FORWARD -p tcp -d %2$s --dport %1$d -j ACCEPT
                        iptables -t nat -C POSTROUTING -j MASQUERADE 2>/dev/null || iptables -t nat -A POSTROUTING -j MASQUERADE
                        
                        iptables -C FORWARD -m conntrack --ctstate RELATED,ESTABLISHED -j ACCEPT 2>/dev/null || iptables -I FORWARD 1 -m conntrack --ctstate RELATED,ESTABLISHED -j ACCEPT
                        iptables -t nat -C PREROUTING -p tcp --dport %1$d -d %3$s -j DNAT --to-destination %2$s:%1$d 2>/dev/null || iptables -t nat -A PREROUTING -p tcp --dport %1$d -d %3$s -j DNAT --to-destination %2$s:%1$d
                        """,
                portForwarding.getServerPort(), vm.getComputeServer().getIp(), externalRouter.getIp()
        );

        String parameters = String.format(
                "%d %d %s %s %s %s %s %s",
                portForwarding.getServerPort(),
                portForwarding.getVmPort(),
                router.getInstanceName(),
                port.getIp(),
                vm.getIp(),
                vm.getComputeServer().getIp(),
                forwadingPort.getIface(),
                forwadingPort.getIp() + "/" + subnet.getCidr().split("/")[1]
        );

        try {
            if (portForwarding.getIsHttp()) {
                configNginx(util.copy(externalRouter, Node.class), portForwarding.getPrefixDomain(), vm.getComputeServer().getIp(), portForwarding.getServerPort());
                command = String.format("""
                        %s
                        
                        mkdir -p /etc/nginx/firewall
                        touch /etc/nginx/firewall/%s.conf
                        nginx -t
                        nginx -s reload
                        """, command, portForwarding.getPrefixDomain());
            }

            sshService.executeCommand(util.copy(externalRouter, Node.class), command);
            sshService.executeScript(
                    util.copy(vm.getComputeServer(), Node.class),
                    localScriptStream,
                    parameters,
                    UUID.randomUUID() + "-create-port-forwarding.sh");
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        portForwarding.setRouterId(router.getId());
        portForwarding.setRouterPortId(forwadingPort.getId());
        portForwarding.setExternalRouterId(externalRouter.getId());
        if (!portForwarding.getIsHttp()) {
            portForwarding.setPrefixDomain(appDomain);
        }

        if (portForwarding.getIsHttp()) {
            CloudflareRequest request = CloudflareRequest.builder()
                    .ttl(1400)
                    .type("A")
                    .content(externalRouter.getIp())
                    .proxied(Boolean.FALSE)
                    .name(portForwarding.getPrefixDomain() + "." + appDomain)
                    .build();
            cloudflareService.createDomain(request);
        }
    }

    private void configNginx(Node node, String prefixDomain, String ip, int port) {
        String template = null;
        try {
            ClassPathResource resource = new ClassPathResource("templates/nginx.conf.tpl");
            template = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            String config = template
                    .replace("${DOMAIN}", prefixDomain + "." + appDomain)
                    .replace("${PARENT_DOMAIN}", appDomain)
                    .replace("${PREFIX}", prefixDomain)
                    .replace("${VM_IP}", ip)
                    .replace("${PORT}", String.valueOf(port));

            Path path = Files.createTempFile("nginx-", ".conf");
            Files.writeString(path, config);

            InputStream inputStream = new FileInputStream(path.toFile());
            sshService.copyFile(node, inputStream, "/etc/nginx/conf.d/" + prefixDomain + ".conf");

            Files.delete(path);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void deletePortForwarding(VirtualMachineResponse vm, PortForwarding portForwarding) {
        Router router = this.routerRepository.findBySubnetId(vm.getSubnetId()).orElseThrow(() -> new IllegalArgumentException("not found router by subnet id: " + vm.getSubnetId()));

        Server externalRouter = this.serverRepository.findAllByKeyword(ServerType.ROUTER.getValue(), null, Status.ACTIVE.getValue())
                .stream()
                .findAny()
                .orElseThrow(() -> new IllegalArgumentException("not found external router"));

        String command = String.format("""
                        iptables -t nat -D PREROUTING -p tcp --dport %1$d -j DNAT --to-destination %2$s:%1$d 2>/dev/null
                        iptables -D FORWARD -p tcp -d %2$s --dport %1$d -j ACCEPT 2>/dev/null
                        """,
                portForwarding.getServerPort(), vm.getComputeServer().getIp()
        );

        if (portForwarding.getIsHttp()) {
            String domainConf = portForwarding.getPrefixDomain() + ".conf";
            command = String.format("""
                    %s
                    rm -f /etc/nginx/conf.d/%s
                    rm -f /etc/nginx/firewall/%s
                    nginx -t
                    nginx -s reload
                    """, command, domainConf, domainConf);
        }
        sshService.executeCommand(util.copy(externalRouter, Node.class), command);

        if (portForwarding.getIsHttp()) {
            CloudflareRequest request = CloudflareRequest.builder()
                    .name(portForwarding.getPrefixDomain() + "." + appDomain)
                    .build();
            cloudflareService.deleteDomain(request);
        }
    }
}
