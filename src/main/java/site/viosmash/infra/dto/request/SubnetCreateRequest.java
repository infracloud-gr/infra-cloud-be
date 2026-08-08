package site.viosmash.infra.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import site.viosmash.infra.util.enums.Constant;

@Data
public class SubnetCreateRequest {

    private String name;

    @NotNull(message = "network id can't be null")
    private String networkId;

    @Pattern(regexp = Constant.CIDR_REGEX, message = "Your cidr invalid")
    private String cidr;

    @Pattern(regexp = Constant.IP_REGEX)
    private String gatewayIp;


    @Pattern(regexp = Constant.IP_REGEX)
    private String startIp;


    @Pattern(regexp = Constant.IP_REGEX)
    private String endIp;

    private String dnsNameServers;
}