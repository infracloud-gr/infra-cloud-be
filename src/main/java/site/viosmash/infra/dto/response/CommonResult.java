package site.viosmash.infra.dto.response;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class CommonResult <T>{

    private String message;

    private Integer statusCode;

    private T data;

    public CommonResult(String message, Integer statusCode, T data) {
        this.message = message;
        this.statusCode = statusCode;
        this.data = data;
    }

    public static <T> CommonResult<T> success(String message, Integer code, T data) {
        return new CommonResult<>(message, code, data);
    }

    public static <T> CommonResult<T> success(T data) {
        return success("", 200, data);
    }

    public static <T> CommonResult<T> success(Integer code, T data) {
        return success("", code, data);
    }

    public static <T> CommonResult<T> error(String message, Integer code) {
        return new CommonResult<>(message, code, null);
    }
}