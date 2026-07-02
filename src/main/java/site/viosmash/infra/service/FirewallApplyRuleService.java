package site.viosmash.infra.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.agent.Node;
import site.viosmash.infra.dto.response.FirewallApplyRuleResponse;
import site.viosmash.infra.dto.response.PortResponse;
import site.viosmash.infra.dto.response.VirtualMachineResponse;
import site.viosmash.infra.entity.*;
import site.viosmash.infra.repository.*;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.*;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class FirewallApplyRuleService {

    private static final String CLOUD_FW_CHAIN = "CLOUD_FW";

    private final FirewallApplyRuleRepository firewallApplyRulesRepository;

    private final FirewallRuleRepository firewallRuleRepository;

    private final SshService sshService;

    private final RouterRepository routerRepository;

    private final VirtualMachineRepository virtualMachineRepository;

    private final SubnetRepository subnetRepository;

    private final NetworkRepository networkRepository;

    private final PortRepository portRepository;

    private final ServerRepository serverRepository;

    private final Util util;

    @Transactional
    public void apply(String vmId, String firewallId) {
        refresh(vmId, firewallId);

        FirewallApplyRule applyRule = new FirewallApplyRule();
        applyRule.setFirewallId(firewallId);
        applyRule.setDeviceId(vmId);
        applyRule.setDeviceType(DeviceType.VM_INSTANCE.getValue());
        firewallApplyRulesRepository.save(applyRule);
    }

    @Transactional
    public void remove(String vmId, String firewallId) {
        VirtualMachineResponse vm = virtualMachineRepository
                .findOneById(vmId)
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + vmId));

        Subnet subnet = subnetRepository.findById(vm.getSubnetId())
                .orElseThrow(() -> new IllegalArgumentException("not found subnet id: " + vm.getSubnetId()));
        Network net = networkRepository.findById(subnet.getNetworkId())
                .orElseThrow(() -> new IllegalArgumentException("not found network id: " + subnet.getNetworkId()));
        Router router = routerRepository.findByNetworkId(net.getId())
                .orElseThrow(() -> new IllegalArgumentException("not found router for network: " + net.getId()));

        String nsPrefix = "ip netns exec " + router.getInstanceName() + " ";
        String vmChain = "FW_" + vm.getCode();
        String ipsetName = "SET_" + vm.getCode();

        List<String> commands = new ArrayList<>();

        // 1. Remove dispatcher rules (both src and dst)
        commands.add(nsPrefix + "iptables -D " + CLOUD_FW_CHAIN
                + " -m set --match-set " + ipsetName + " src -j " + vmChain + " 2>/dev/null || true");

        commands.add(nsPrefix + "iptables -D " + CLOUD_FW_CHAIN
                + " -m set --match-set " + ipsetName + " dst -j " + vmChain + " 2>/dev/null || true");

        commands.add(nsPrefix + "iptables -F " + vmChain + " 2>/dev/null || true");
        commands.add(nsPrefix + "iptables -X " + vmChain + " 2>/dev/null || true");
        commands.add(nsPrefix + "ipset destroy " + ipsetName + " 2>/dev/null || true");

        String fullCommand = String.join("; ", commands);
        List<Server> servers = serverRepository.findAllByKeyword(ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue());

        for (Server server : servers) {
            sshService.executeCommand(util.copy(server, Node.class), fullCommand);
        }
        firewallApplyRulesRepository.deleteByDeviceIdAndFirewallId(vmId, firewallId);
        log.info("Removed firewall for VM: {}, chain: {}, ipset: {}", vmId, vmChain, ipsetName);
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

    private String buildVmChainRule(FirewallRule rule, String nsPrefix, String vmChain) {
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

        return nsPrefix + "iptables -A " + vmChain
                + (spec.isEmpty() ? "" : " " + spec)
                + " -j " + rule.getAction();
    }

    public void refresh(String vmId, String firewallId) {
        VirtualMachineResponse vm = virtualMachineRepository
                .findOneById(vmId)
                .orElseThrow(() -> new IllegalArgumentException("not found vm with id: " + vmId));

        Subnet subnet = subnetRepository.findById(vm.getSubnetId())
                .orElseThrow(() -> new IllegalArgumentException("not found subnet id: " + vm.getSubnetId()));
        Network net = networkRepository.findById(subnet.getNetworkId())
                .orElseThrow(() -> new IllegalArgumentException("not found network id: " + subnet.getNetworkId()));
        Router router = routerRepository.findByNetworkId(net.getId())
                .orElseThrow(() -> new IllegalArgumentException("not found router for network: " + net.getId()));

        String nsPrefix = "ip netns exec " + router.getInstanceName() + " ";
        String vmChain = "FW_" + vm.getCode();
        String ipsetName = "SET_" + vm.getCode();

        List<PortResponse> vmPorts = portRepository.findAllByKeyword(vmId, DeviceType.VM_INSTANCE.getValue(), null);
        List<String> vmIps = vmPorts.stream()
                .map(PortResponse::getIp)
                .filter(ip -> ip != null && !ip.trim().isEmpty())
                .collect(Collectors.toList());

        if (vmIps.isEmpty()) {
            log.warn("No IPs found for VM: {}, skipping firewall apply", vmId);
            return;
        }

        boolean alreadyApplied = firewallApplyRulesRepository.existsByFirewallIdAndDeviceIdAndDeviceType(firewallId, vmId, DeviceType.VM_INSTANCE.getValue());
        if (alreadyApplied) {
            throw new IllegalArgumentException("Firewall " + firewallId + " is already applied to device " + vmId);
        }

        List<FirewallRule> allFirewallRules = new ArrayList<>();
        allFirewallRules.addAll(firewallRuleRepository.findAllByFirewallId(firewallId));
        allFirewallRules.sort(Comparator.comparingInt(r -> r.getPriority() != null ? r.getPriority() : Integer.MAX_VALUE));

        List<String> commands = new ArrayList<>();
        commands.add(nsPrefix + "iptables -N " + CLOUD_FW_CHAIN + " 2>/dev/null || true");

        commands.add(nsPrefix + "iptables -C FORWARD -j " + CLOUD_FW_CHAIN + " 2>/dev/null || "
                + nsPrefix + "iptables -I FORWARD -j " + CLOUD_FW_CHAIN);
        commands.add(nsPrefix + "iptables -N " + vmChain + " 2>/dev/null || true");

        commands.add(nsPrefix + "ipset create " + ipsetName + " hash:ip -exist");
        commands.add(nsPrefix + "ipset flush " + ipsetName);

        for (String ip : vmIps) {
            commands.add(nsPrefix + "ipset add " + ipsetName + " " + ip.trim() + " -exist");
        }

        // 12. Ensure dispatcher rule exists (match on src OR dst to catch both directions)
        commands.add(nsPrefix + "iptables -C " + CLOUD_FW_CHAIN
                + " -m set --match-set " + ipsetName + " src -j " + vmChain
                + " 2>/dev/null || "
                + nsPrefix + "iptables -I " + CLOUD_FW_CHAIN
                + " -m set --match-set " + ipsetName + " src -j " + vmChain);

        commands.add(nsPrefix + "iptables -C " + CLOUD_FW_CHAIN
                + " -m set --match-set " + ipsetName + " dst -j " + vmChain
                + " 2>/dev/null || "
                + nsPrefix + "iptables -I " + CLOUD_FW_CHAIN
                + " -m set --match-set " + ipsetName + " dst -j " + vmChain);

        commands.add(nsPrefix + "iptables -F " + vmChain);
        for (FirewallRule rule : allFirewallRules) {
            commands.add(buildVmChainRule(rule, nsPrefix, vmChain));
        }

        commands.add(nsPrefix + "iptables -A " + vmChain + " -j RETURN");
        commands.add(nsPrefix + "iptables -A " + CLOUD_FW_CHAIN + " -j RETURN 2>/dev/null || "
                + nsPrefix + "iptables -A " + CLOUD_FW_CHAIN + " -j RETURN");

        String fullCommand = String.join("; ", commands);
        List<Server> servers = serverRepository.findAllByKeyword(ServerType.COMPUTE.getValue(), null, Status.ACTIVE.getValue());

        for (Server server : servers) {
            sshService.executeCommand(util.copy(server, Node.class), fullCommand);
        }

        log.info("Applied firewall for VM: {}, chain: {}, ipset: {}, rules: {}", vmId, vmChain, ipsetName, allFirewallRules.size());
    }
}