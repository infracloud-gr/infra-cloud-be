package site.viosmash.infra.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.Arrays;
import java.util.List;

@Data
@AllArgsConstructor
public class PortResponse {

    private String id;

    private String iface;

    private String macAddress;

    private String ip;

    private List<String> domainNameServers;

    private Integer portType;

    private String networkId;

    private String networkName;

    private String networkLibvirtName;

    private String networkOvsName;

    private String subnetId;

    private String gateway;

    private int vlanId;

    private String cidr;

    private SubnetResponse subnet;

    private String subnetName;

    private Integer status;

    public PortResponse(String id, String iface, String subnetId, String macAddress, String ip, Integer status) {
        this.id = id;
        this.iface = iface;
        this.subnetId = subnetId;
        this.macAddress = macAddress;
        this.ip = ip;
        this.status = status;
    }

    public PortResponse(String id, String iface, String macAddress, String ip, Integer status, SubnetResponse subnet) {
        this.id = id;
        this.iface = iface;
        this.macAddress = macAddress;
        this.ip = ip;
        this.status = status;
        this.subnet = subnet;
    }

    public PortResponse(String id, String iface, String networkId, String networkName, String macAddress, String ip, int vlanId, String gateway, String subnetId, String domainNameServers, String networkLibvirtName, Integer portType, String cidr, String subnetName, String networkOvsName, Integer status) {
        this.id = id;
        this.iface = iface;
        this.networkId = networkId;
        this.networkName = networkName;
        this.macAddress = macAddress;
        this.ip = ip;
        this.vlanId = vlanId;
        this.gateway = gateway;
        this.subnetId = subnetId;
        this.domainNameServers = domainNameServers == null ? List.of() : Arrays.stream(domainNameServers.split(",")).map(r -> r.trim()).toList();
        this.networkLibvirtName = networkLibvirtName;
        this.portType = portType;
        this.cidr = cidr;
        this.subnetName = subnetName;
        this.networkOvsName = networkOvsName;
        this.status = status;
    }
}