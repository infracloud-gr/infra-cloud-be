package site.viosmash.infra.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class VirtualMachineCreateRequest {

    @NotEmpty(message = "name of vm can't be empty")
    private String name;

    @NotNull(message = "flavor id can't be null")
    private String flavorId;

    @NotNull(message = "subnet id can't be null")
    private String subnetId;

    @NotNull(message = "cloudImage id can't be null")
    private String cloudImageId;

    private String password;

    private String sshKeyId;
}