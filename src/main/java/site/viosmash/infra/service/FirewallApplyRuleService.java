package site.viosmash.infra.service;

import lombok.Getter;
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
import site.viosmash.infra.util.aspect.log.LogActivity;
import site.viosmash.infra.util.enums.Module;
import site.viosmash.infra.util.enums.*;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class FirewallApplyRuleService {

    private static final String CLOUD_FW_CHAIN = "CLOUD_FW";
    private static final String NGINX_FIREWALL_DIR = "/etc/nginx/firewall";
    private static final String NGINX_CONF_DIR = "/etc/nginx/conf.d";

    @Getter
    private final FirewallApplyRuleRepository firewallApplyRulesRepository;

    private final FirewallRuleRepository firewallRuleRepository;

    private final SshService sshService;

    private final RouterRepository routerRepository;

    private final VirtualMachineRepository virtualMachineRepository;

    private final SubnetRepository subnetRepository;

    private final NetworkRepository networkRepository;

    private final PortRepository portRepository;

    private final ServerRepository serverRepository;

    private final PortForwardingRepository portForwardingRepository;

    private final Util util;

    @Transactional
    @LogActivity(action = Action.UPDATE, module = Module.FIREWALL, description = "Áp dụng bức tường lửa #{#firewallId} cho máy ảo #{#vmId}")
    public void apply(String vmId, String firewallId) {
        boolean alreadyApplied = firewallApplyRulesRepository.existsByVmId(vmId);
        if (alreadyApplied) {
            throw new IllegalArgumentException("Mỗi máy ảo chỉ được gắn vào 1 tường lửa duy nhất, bạn nên cập nhật luật trong tường lửa đã dùng và click refresh đề làm mới");
        }

        refresh(vmId, firewallId);

        FirewallApplyRule applyRule = new FirewallApplyRule();
        applyRule.setFirewallId(firewallId);
        applyRule.setVmId(vmId);
        firewallApplyRulesRepository.save(applyRule);
    }

    @Transactional
    @LogActivity(action = Action.UPDATE, module = Module.FIREWALL, description = "Gỡ tường lửa #{#firewallId} khỏi máy ảo #{#vmId}")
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

        // Clean up gateway firewall rules for port forwarding
        removeRuleForPortForwarding(vm);

        firewallApplyRulesRepository.deleteByVmIdAndFirewallId(vmId, firewallId);
        log.info("Removed firewall for VM: {}, chain: {}, ipset: {}", vmId, vmChain, ipsetName);
    }

    public List<FirewallApplyRuleResponse> getList(String vmId) {
        List<FirewallApplyRuleResponse> firewallApplyRules = firewallApplyRulesRepository.findAllByVmId(vmId);
        firewallApplyRules.forEach(firewallRule -> {
            firewallRule.setFirewallRules(firewallRuleRepository.findAllByFirewallId(firewallRule.getId()));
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

    public void refreshManual(String vmId, String firewallId) {
        refresh(vmId, firewallId);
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

        // check if firewall rule has restricted port forwarding
        checkRuleForPortForwarding(vm, allFirewallRules);

        log.info("Applied firewall for VM: {}, chain: {}, ipset: {}, rules: {}", vmId, vmChain, ipsetName, allFirewallRules.size());
    }

    public void syncGatewayRulesForVm(VirtualMachineResponse vm) {
        List<FirewallApplyRuleResponse> appliedFirewalls = firewallApplyRulesRepository.findAllByVmId(vm.getId());
        if (appliedFirewalls.isEmpty()) {
            return;
        }

        List<FirewallRule> allFirewallRules = new ArrayList<>();
        for (FirewallApplyRuleResponse fw : appliedFirewalls) {
            allFirewallRules.addAll(firewallRuleRepository.findAllByFirewallId(fw.getId()));
        }
        allFirewallRules.sort(Comparator.comparingInt(r -> r.getPriority() != null ? r.getPriority() : Integer.MAX_VALUE));

        checkRuleForPortForwarding(vm, allFirewallRules);
    }

    private void checkRuleForPortForwarding(VirtualMachineResponse vm, List<FirewallRule> rules) {
        List<PortForwarding> portForwardings = this.portForwardingRepository.findAllByKeyword(vm.getId());
        if (portForwardings.isEmpty()) {
            return;
        }

        String computeServerIp = vm.getComputeServer().getIp();

        String vmCode = vm.getId().replace("-", "").substring(0, 16);
        String vmChain = "FW_" + vmCode;

        // Group port forwardings by external router ID
        Map<String, List<PortForwarding>> routerMap = portForwardings.stream()
                .filter(p -> p.getExternalRouterId() != null)
                .collect(Collectors.groupingBy(PortForwarding::getExternalRouterId));

        for (Map.Entry<String, List<PortForwarding>> entry : routerMap.entrySet()) {
            String externalRouterId = entry.getKey();
            List<PortForwarding> pfs = entry.getValue();

            Server server = this.serverRepository.findByIdAndStatusIn(
                    externalRouterId,
                    List.of(Status.ACTIVE.getValue(), Status.MAINTAIN.getValue())
            );

            if (server == null) {
                log.warn("External router {} not found or inactive for VM: {}", externalRouterId, vm.getId());
                continue;
            }

            List<String> commands = new ArrayList<>();
            boolean hasHttpPortForwarding = false;

            // 1. Create and flush VM chain on the gateway
            commands.add("iptables -N " + vmChain + " 2>/dev/null || true");
            commands.add("iptables -F " + vmChain);

            // 2. Configure jump and rules for each port forwarding
            for (PortForwarding pf : pfs) {
                int serverPort = pf.getServerPort();

                // Delete default unconditional ACCEPT rule added by PortForwardingListener
                commands.add("iptables -D FORWARD -p tcp -d " + computeServerIp + " --dport " + serverPort + " -j ACCEPT 2>/dev/null || true");

                // Ensure jump rule from FORWARD to vmChain exists
                commands.add("iptables -C FORWARD -p tcp -d " + computeServerIp + " --dport " + serverPort + " -j " + vmChain + " 2>/dev/null || "
                        + "iptables -I FORWARD 2 -p tcp -d " + computeServerIp + " --dport " + serverPort + " -j " + vmChain + " 2>/dev/null || "
                        + "iptables -A FORWARD -p tcp -d " + computeServerIp + " --dport " + serverPort + " -j " + vmChain);

                // Collect rules matching this port forwarding
                List<FirewallRule> matchedRules = rules.stream()
                        .filter(rule -> matchesPortForwarding(rule, pf))
                        .toList();

                if (matchedRules.isEmpty()) {
                    // No specific firewall rule for this port forwarding -> retain default access
                    commands.add("iptables -A " + vmChain + " -p tcp -d " + computeServerIp + " --dport " + serverPort + " -j ACCEPT");
                } else {
                    boolean hasAccept = false;
                    boolean hasDrop = false;

                    for (FirewallRule rule : matchedRules) {
                        commands.add(buildGatewayChainRule(rule, vmChain, computeServerIp, serverPort));
                        if ("ACCEPT".equalsIgnoreCase(rule.getAction())) {
                            hasAccept = true;
                        } else {
                            hasDrop = true;
                        }
                    }

                    // If user only configured ACCEPT rules (whitelist), drop unmatched traffic for this port
                    if (hasAccept && !hasDrop) {
                        commands.add("iptables -A " + vmChain + " -p tcp -d " + computeServerIp + " --dport " + serverPort + " -j DROP");
                    } else if (hasDrop && !hasAccept) {
                        // If user only configured DROP rules (blacklist), accept unmatched traffic for this port
                        commands.add("iptables -A " + vmChain + " -p tcp -d " + computeServerIp + " --dport " + serverPort + " -j ACCEPT");
                    }
                }

                // 3. Enforce per-domain firewall rules in Nginx for HTTP/HTTPS port forwarding
                if (Boolean.TRUE.equals(pf.getIsHttp())
                        && pf.getPrefixDomain() != null
                        && !pf.getPrefixDomain().isBlank()) {
                    hasHttpPortForwarding = true;
                    commands.addAll(buildNginxFirewallCommands(pf.getPrefixDomain().trim(), matchedRules));
                }
            }

            commands.add("iptables -A " + vmChain + " -j RETURN");

            if (hasHttpPortForwarding) {
                commands.add("nginx -t && nginx -s reload");
            }

            String finals = String.join("; ", commands);
            log.info("Applying gateway firewall rules on router {}: {}", server.getIp(), finals);
            sshService.executeCommand(util.copy(server, Node.class), finals);
        }
    }

    private void removeRuleForPortForwarding(VirtualMachineResponse vm) {
        List<PortForwarding> portForwardings = this.portForwardingRepository.findAllByKeyword(vm.getId());
        if (portForwardings.isEmpty()) {
            return;
        }

        String computeServerIp = vm.getComputeServer().getIp();

        String vmCode = vm.getId().replace("-", "").substring(0, 16);
        String vmChain = "FW_" + vmCode;

        Map<String, List<PortForwarding>> routerMap = portForwardings.stream()
                .filter(p -> p.getExternalRouterId() != null)
                .collect(Collectors.groupingBy(PortForwarding::getExternalRouterId));

        for (Map.Entry<String, List<PortForwarding>> entry : routerMap.entrySet()) {
            Server server = this.serverRepository.findByIdAndStatusIn(
                    entry.getKey(),
                    List.of(Status.ACTIVE.getValue(), Status.MAINTAIN.getValue())
            );
            if (server == null) continue;

            List<String> commands = new ArrayList<>();
            boolean hasHttpPortForwarding = false;

            for (PortForwarding pf : entry.getValue()) {
                int serverPort = pf.getServerPort();
                commands.add("iptables -D FORWARD -p tcp -d " + computeServerIp + " --dport " + serverPort + " -j " + vmChain + " 2>/dev/null || true");
                commands.add("iptables -C FORWARD -p tcp -d " + computeServerIp + " --dport " + serverPort + " -j ACCEPT 2>/dev/null || "
                        + "iptables -A FORWARD -p tcp -d " + computeServerIp + " --dport " + serverPort + " -j ACCEPT");

                if (Boolean.TRUE.equals(pf.getIsHttp())
                        && pf.getPrefixDomain() != null
                        && !pf.getPrefixDomain().isBlank()) {
                    hasHttpPortForwarding = true;
                    String fwFile = NGINX_FIREWALL_DIR + "/" + pf.getPrefixDomain().trim() + ".conf";
                    commands.add("mkdir -p " + NGINX_FIREWALL_DIR + " && : > " + fwFile);
                }
            }
            commands.add("iptables -F " + vmChain + " 2>/dev/null || true");
            commands.add("iptables -X " + vmChain + " 2>/dev/null || true");

            if (hasHttpPortForwarding) {
                commands.add("nginx -t && nginx -s reload");
            }

            String finals = String.join("; ", commands);
            sshService.executeCommand(util.copy(server, Node.class), finals);
            log.info("Removed gateway firewall rules for VM: {}, chain: {} on router: {}", vm.getId(), vmChain, server.getIp());
        }
    }

    private List<String> buildNginxFirewallCommands(String prefixDomain, List<FirewallRule> matchedRules) {
        List<String> cmds = new ArrayList<>();
        String fwFile = NGINX_FIREWALL_DIR + "/" + prefixDomain + ".conf";
        String domainConf = NGINX_CONF_DIR + "/" + prefixDomain + ".conf";

        cmds.add("mkdir -p " + NGINX_FIREWALL_DIR);

        // Ensure existing domain nginx configs also include the per-domain firewall file
        cmds.add("if [ -f " + domainConf + " ] && ! grep -q '" + fwFile + "' " + domainConf + "; then "
                + "sed -i '/location \\//i \\    include " + fwFile.replace("/", "\\/") + ";' " + domainConf
                + "; fi");

        if (matchedRules.isEmpty()) {
            cmds.add(": > " + fwFile);
            return cmds;
        }

        List<String> directives = new ArrayList<>();
        boolean hasAccept = false;
        boolean hasDrop = false;

        for (FirewallRule rule : matchedRules) {
            boolean isAccept = "ACCEPT".equalsIgnoreCase(rule.getAction());
            String directive = isAccept ? "allow" : "deny";
            String source = normalizeNginxSource(rule.getSourceIp());
            directives.add(directive + " " + source + ";");

            if (isAccept) {
                hasAccept = true;
            } else {
                hasDrop = true;
            }
        }

        if (hasAccept && !hasDrop) {
            directives.add("deny all;");
        } else if (hasDrop && !hasAccept) {
            directives.add("allow all;");
        }

        String printfArgs = directives.stream()
                .map(d -> "'" + d + "'")
                .collect(Collectors.joining(" "));

        cmds.add("printf '%s\\n' " + printfArgs + " > " + fwFile);
        return cmds;
    }

    private String normalizeNginxSource(String sourceIp) {
        if (sourceIp == null || sourceIp.trim().isEmpty()) {
            return "all";
        }
        String trimmed = sourceIp.trim();
        if (trimmed.equals("0.0.0.0/0")
                || trimmed.equals("::/0")
                || trimmed.equalsIgnoreCase("any")
                || trimmed.equalsIgnoreCase("all")) {
            return "all";
        }
        // Sanitize to valid IP/CIDR characters only
        String sanitized = trimmed.replaceAll("[^0-9a-fA-F.:/]", "");
        return sanitized.isEmpty() ? "all" : sanitized;
    }

    private boolean matchesPortForwarding(FirewallRule rule, PortForwarding pf) {
        if (rule.getProtocol() != null && rule.getProtocol() != ProtocolType.TCP.getValue()) {
            return false;
        }

        String portRange = rule.getPortRange();
        if (portRange == null || portRange.trim().isEmpty() || portRange.trim().equalsIgnoreCase("all")) {
            return true;
        }

        String pr = portRange.trim();
        if (portMatchesRange(pf.getVmPort(), pr)) {
            return true;
        }

        if (Boolean.TRUE.equals(pf.getIsHttp())) {
            return portMatchesRange(80, pr) || portMatchesRange(443, pr);
        }

        return false;
    }

    private boolean portMatchesRange(int targetPort, String pr) {
        if (pr.contains("-")) {
            String[] parts = pr.split("-");
            try {
                int start = Integer.parseInt(parts[0].trim());
                int end = Integer.parseInt(parts[1].trim());
                return targetPort >= start && targetPort <= end;
            } catch (NumberFormatException e) {
                return false;
            }
        }

        try {
            int port = Integer.parseInt(pr);
            return targetPort == port;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private String buildGatewayChainRule(FirewallRule rule, String vmChain, String computeServerIp, int serverPort) {
        StringBuilder ruleSpec = new StringBuilder();
        ruleSpec.append("-p tcp ");

        if (rule.getSourceIp() != null && !rule.getSourceIp().trim().isEmpty()) {
            ruleSpec.append("-s ").append(rule.getSourceIp().trim()).append(" ");
        }

        ruleSpec.append("-d ").append(computeServerIp).append(" ");
        ruleSpec.append("--dport ").append(serverPort).append(" ");

        String action = (rule.getAction() != null && !rule.getAction().trim().isEmpty())
                ? rule.getAction().trim().toUpperCase()
                : "ACCEPT";

        ruleSpec.append("-j ").append(action);
        return "iptables -A " + vmChain + " " + ruleSpec.toString().trim();
    }
}