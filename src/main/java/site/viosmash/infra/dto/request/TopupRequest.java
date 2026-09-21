package site.viosmash.infra.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class TopupRequest {

    @NotNull(message = "Số tiền không được để trống")
    @DecimalMin(value = "2000", message = "Số tiền nạp tối thiểu là 2,000 VND")
    private BigDecimal amount;

    private String description;
}
