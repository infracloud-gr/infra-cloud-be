package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.dto.response.FirewallApplyRuleResponse;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.*;
import site.viosmash.infra.repository.*;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.*;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class FirewallApplyRuleService {

    private final FirewallApplyRuleRepository firewallApplyRulesRepository;

    private final FirewallRuleRepository firewallRuleRepository;

    private final SshService sshService;

    private final RouterRepository routerRepository;

    private final FirewallRepository firewallRepository;

    private final VirtualMachineRepository virtualMachineRepository;

    private final SubnetRepository subnetRepository;

    private final NetworkRepository networkRepository;

    private final PortRepository portRepository;

    private final ServerRepository serverRepository;

    private final Util util;

    public void apply(String firewallId, String deviceId, Integer deviceType) {
        List<FirewallRule> firewallRules = firewallRuleRepository.findAllByFirewallId(firewallId);
        if (firewallRules.isEmpty()) return;

        if (deviceType == DeviceType.ROUTER.getValue()) {
            Router router = routerRepository.findById(deviceId).orElseThrow(() -> new IllegalArgumentException("not found router with id: " + deviceId));
            String commands = firewallRules.stream().map(rule -> {
                return buildCommand(rule, "ip netns exec " + router.getInstanceName() + " ");
            }).collect(Collectors.joining("; "));

            List<Server> servers = serverRepository.findAllByKeyword(ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue());
            for (Server server : servers) {
                sshService.executeCommand(util.copy(server, Node.class), commands);
            }

            log.info("Apply firewall for router: {}", commands);
        }

        FirewallApplyRule applyRule = new FirewallApplyRule();
        applyRule.setFirewallId(firewallId);
        applyRule.setDeviceId(deviceId);
        applyRule.setDeviceType(deviceType);
        firewallApplyRulesRepository.save(applyRule);
    }

    public void remove(String firewallId, String deviceId, Integer deviceType) {

    }

    public void applyNat(String virtualMachineId) {
        VirtualMachineResponse vm = virtualMachineRepository
                .findOneById(virtualMachineId)
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + virtualMachineId));

        Node node = util.copy(vm.getComputeServer(), Node.class);
        Subnet subnet = subnetRepository.findById(vm.getSubnetId())
                .orElseThrow(() -> new IllegalArgumentException("not found subnet id: " + vm.getSubnetId()));
        Network net = networkRepository.findById(subnet.getNetworkId())
                .orElseThrow(() -> new IllegalArgumentException("not found network id: " + subnet.getNetworkId()));
        Router router = routerRepository.findByNetworkId(net.getId())
                .orElseThrow(() -> new IllegalArgumentException("not found router with code: " + "router-network-" + net.getCode()));

        boolean isExistsNat = this.portRepository.findOneByKeyword(
                        null, null, null, null,
                        DeviceType.ROUTER.getValue(), router.getId(), PortType.NAT.getValue(), null, null)
                .isPresent();
        if (isExistsNat) return;

        String scriptPath = Constant.NAT_SCRIPT;
        InputStream localScriptStream = FirewallApplyRuleService.class
                .getClassLoader()
                .getResourceAsStream(scriptPath);
        String parameters = String.format(
                "%s %s",
                router.getInstanceName(),
                node.getIp()
        );

        try {
            String routerRandomIp = sshService.executeScript(node, localScriptStream, parameters, "apply-nat.sh");

            while (portRepository.findOneByKeyword(
                    null, null, routerRandomIp, null,
                    DeviceType.ROUTER.getValue(), router.getId(), null, null, null
            ).isEmpty()) {
                Port port = new Port().setIp(routerRandomIp)
                        .setDeviceType(DeviceType.ROUTER.getValue())
                        .setPortType(PortType.NAT.getValue())
                        .setDeviceId(router.getId());
                portRepository.save(port);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public List<FirewallApplyRuleResponse> getListByDevice(Integer device, String deviceId) {
        List<FirewallApplyRuleResponse> firewallApplyRules = firewallApplyRulesRepository.findByDevice(device, deviceId);
        firewallApplyRules.forEach(firewallRule -> {
            firewallRule.setFirewallRules(firewallRuleRepository.findAllByFirewallId(firewallRule.getFirewallId()));
        });
        return firewallApplyRules;
    }

    public String buildCommand(FirewallRule rule, String prefixCommand) {

        String chain = FirewallRuleType.getName(rule.getType());
        String proto = "";

        if (rule.getProtocol() == ProtocolType.TCP.getValue()) proto = "tcp";
        else if (rule.getProtocol() == ProtocolType.UDP.getValue()) proto = "udp";
        else if (rule.getProtocol() == ProtocolType.ICMP.getValue()) proto = "icmp";

        StringBuilder ruleSpec = new StringBuilder();

        if (!proto.isEmpty()) {
            ruleSpec.append("-p ").append(proto).append(" ");
        }

        if (rule.getSourceIp() != null && !rule.getSourceIp().trim().isEmpty()) {
            ruleSpec.append("-s ").append(rule.getSourceIp().trim()).append(" ");
        }

        if (rule.getDestinationIp() != null && !rule.getDestinationIp().trim().isEmpty()) {
            ruleSpec.append("-d ").append(rule.getDestinationIp().trim()).append(" ");
        }

        if (!proto.equals("icmp")
                && rule.getPortRange() != null
                && !rule.getPortRange().trim().isEmpty()
                && !rule.getPortRange().toLowerCase().contains("all")) {

            String pr = rule.getPortRange().trim();

            if (pr.contains("-")) {
                String[] parts = pr.split("-");
                ruleSpec.append("--dport ")
                        .append(parts[0])
                        .append(":")
                        .append(parts[1])
                        .append(" ");
            } else {
                ruleSpec.append("--dport ").append(pr).append(" ");
            }
        }

        String spec = ruleSpec.toString().trim();

        StringBuilder cmd = new StringBuilder();

        cmd.append(prefixCommand)
                .append(" iptables -D ").append(chain)
                .append(" ").append(spec)
                .append(String.format(" -j %s 2>/dev/null; ", rule.getAction()));

        cmd.append(prefixCommand)
                .append(" iptables -I ").append(chain)
                .append(" ").append(spec)
                .append(" -j ")
                .append(rule.getAction());

        return cmd.toString();
    }
}