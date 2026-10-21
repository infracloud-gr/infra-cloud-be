package site.viosmash.infra.util.enums;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public enum TransactionType {

    TOPUP_PAYOS(1),
    HOURLY_CHARGE(2),
    MINUTE_CHARGE(5),
    REFUND(3),
    MANUAL_ADJUST(4);

    @Getter
    int value;
}
