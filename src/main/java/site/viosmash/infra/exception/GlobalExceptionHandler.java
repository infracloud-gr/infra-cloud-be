package site.viosmash.infra.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.ValidationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import site.viosmash.infra.dto.response.CommonResult;

import java.nio.file.AccessDeniedException;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<CommonResult<?>> constraintViolationExceptionHandler(ConstraintViolationException ex) {
        log.error("Constraint violation occurred: {}", ex.getMessage(), ex);

        String errors = ex.getConstraintViolations().stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .collect(Collectors.joining(", "));

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(CommonResult.error(
                        "Validation failed: " + errors,
                        HttpStatus.BAD_REQUEST.value()
                ));
    }

    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<CommonResult<?>> validationException(ValidationException ex) {
        log.error("Validation exception occurred: {}", ex.getMessage(), ex);

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(CommonResult.error(
                        ex.getMessage(),
                        HttpStatus.BAD_REQUEST.value()
                ));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<CommonResult<?>> methodArgumentNotValidExceptionHandler(MethodArgumentNotValidException ex) {
        log.error("Method argument validation failed: {}", ex.getMessage(), ex);

        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getAllErrors().forEach((error) -> {
            String fieldName = ((FieldError) error).getField();
            String errorMessage = error.getDefaultMessage();
            errors.put(fieldName, errorMessage);
        });

        String errorMessage = errors.entrySet().stream()
                .map(entry -> entry.getKey() + ": " + entry.getValue())
                .collect(Collectors.joining(", "));

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(CommonResult.error(
                        errorMessage,
                        HttpStatus.BAD_REQUEST.value()
                ));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<CommonResult<?>> illegalArgumentExceptionHandler(IllegalArgumentException ex) {
        log.error("Illegal argument exception: {}", ex.getMessage(), ex);

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(CommonResult.error(
                        ex.getMessage(),
                        HttpStatus.BAD_REQUEST.value()
                ));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<CommonResult<?>> accessDeniedExceptionHandler(HttpServletRequest request, AccessDeniedException ex) {
        log.error("Access denied for request {}: {}", request.getRequestURI(), ex.getMessage());

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(CommonResult.error(
                        "Access denied: " + ex.getMessage(),
                        HttpStatus.FORBIDDEN.value()
                ));
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<CommonResult<?>> badCredentialExceptionHandler(HttpServletRequest request, BadCredentialsException ex) {
        log.warn("Bad credentials attempt from {}: {}", request.getRemoteAddr(), ex.getMessage());

        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(CommonResult.error(
                        "Invalid username or password",
                        HttpStatus.UNAUTHORIZED.value()
                ));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<CommonResult<?>> methodArgumentTypeMismatchExceptionHandler(MethodArgumentTypeMismatchException ex) {
        log.error("Method argument type mismatch: {}", ex.getMessage(), ex);

        String errorMessage = String.format(
                "Parameter '%s' with value '%s' cannot be converted to type '%s'",
                ex.getName(),
                ex.getValue(),
                ex.getRequiredType() != null ? ex.getRequiredType().getSimpleName() : "unknown"
        );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(CommonResult.error(
                        errorMessage,
                        HttpStatus.BAD_REQUEST.value()
                ));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<CommonResult<?>> missingServletRequestParameterExceptionHandler(MissingServletRequestParameterException ex) {
        log.error("Missing required parameter: {}", ex.getMessage());

        String errorMessage = String.format(
                "Required parameter '%s' of type '%s' is missing",
                ex.getParameterName(),
                ex.getParameterType()
        );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(CommonResult.error(
                        errorMessage,
                        HttpStatus.BAD_REQUEST.value()
                ));
    }

    // Catch any other unhandled exceptions
    @ExceptionHandler(Exception.class)
    public ResponseEntity<CommonResult<?>> globalExceptionHandler(HttpServletRequest request, Exception ex) {
        log.error("Unexpected error occurred while processing request {}: {}",
                request.getRequestURI(), ex.getMessage(), ex);

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(CommonResult.error(
                        "An unexpected error occurred. Please try again later.",
                        HttpStatus.INTERNAL_SERVER_ERROR.value()
                ));
    }
}