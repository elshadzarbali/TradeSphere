package com.tradesphere.tradingservice.exception.handler;

import com.tradesphere.tradingservice.exception.BaseDomainException;
import com.tradesphere.tradingservice.exception.model.ApiErrorResponse;
import com.tradesphere.tradingservice.exception.model.ErrorCode;
import com.tradesphere.tradingservice.exception.model.ValidationError;
import feign.RetryableException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;
import java.util.Set;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    private static final Set<String> SENSITIVE_FIELDS = Set.of("password", "pin", "cvv", "token");

    @ExceptionHandler(BaseDomainException.class)
    public ResponseEntity<ApiErrorResponse> handleDomainException(BaseDomainException ex, HttpServletRequest request) {
        log.warn("Domain exception [{} - {}] on path {}: {}",
                ex.getErrorCode(), ex.getTitle(), request.getRequestURI(), ex.getMessage());

        ApiErrorResponse response = new ApiErrorResponse(
                ex.getHttpStatus(), ex.getErrorCode(), ex.getTitle(), ex.getMessage(),
                request.getRequestURI(), ex.getProperties(), null
        );
        return ResponseEntity.status(ex.getHttpStatus()).body(response);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiErrorResponse handleOptimisticLockingFailure(OptimisticLockingFailureException ex, HttpServletRequest request) {
        log.warn("Optimistic locking failure on path {}: {}", request.getRequestURI(), ex.getMessage());
        ErrorCode code = ErrorCode.CONCURRENT_MODIFICATION;
        return new ApiErrorResponse(
                code.getHttpStatus(), code.getCode(), code.getTitle(),
                "The record was modified by another transaction at the same time. Please retry.",
                request.getRequestURI(), null, null
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiErrorResponse handleValidationExceptions(MethodArgumentNotValidException ex, HttpServletRequest request) {
        List<ValidationError> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(this::mapToValidationError).toList();

        ErrorCode code = ErrorCode.VALIDATION_FAILED;
        return new ApiErrorResponse(
                code.getHttpStatus(), code.getCode(), code.getTitle(),
                "Request payload failed validation.", request.getRequestURI(), null, errors
        );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiErrorResponse handleMalformedJson(HttpMessageNotReadableException ex, HttpServletRequest request) {
        ErrorCode code = ErrorCode.MALFORMED_JSON;
        return new ApiErrorResponse(
                code.getHttpStatus(), code.getCode(), code.getTitle(),
                "The request body is invalid or contains incompatible data types.",
                request.getRequestURI(), null, null
        );
    }

    @ExceptionHandler({ IllegalArgumentException.class, MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class })
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiErrorResponse handleInvalidArgument(Exception ex, HttpServletRequest request) {
        ErrorCode code = ErrorCode.INVALID_ARGUMENT;
        return new ApiErrorResponse(
                code.getHttpStatus(), code.getCode(), code.getTitle(),
                ex.getMessage(), request.getRequestURI(), null, null
        );
    }

    @ExceptionHandler(RetryableException.class)
    public ResponseEntity<ApiErrorResponse> handleFeignRetryableException(
            RetryableException ex, HttpServletRequest request
    ) {
        log.error("Downstream service timeout/unreachable on path {}: {}", request.getRequestURI(), ex.getMessage(), ex);

        ErrorCode errorCode = ErrorCode.DOWNSTREAM_SERVICE_UNAVAILABLE;

        ApiErrorResponse response = new ApiErrorResponse(
                errorCode.getHttpStatus(), errorCode.getCode(), errorCode.getTitle(),
                "Downstream Service timed out or is temporarily unreachable!",
                request.getRequestURI(),
                null,
                null
        );

        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiErrorResponse handleGenericException(Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception on path {}", request.getRequestURI(), ex);
        ErrorCode code = ErrorCode.INTERNAL_ERROR;
        return new ApiErrorResponse(
                code.getHttpStatus(), code.getCode(), code.getTitle(),
                "An unexpected error occurred while processing the request.",
                request.getRequestURI(), null, null
        );
    }

    private ValidationError mapToValidationError(FieldError fieldError) {
        String fieldName = fieldError.getField();
        Object rejectedValue = fieldError.getRejectedValue();
        if (rejectedValue != null && SENSITIVE_FIELDS.contains(fieldName.toLowerCase())) {
            rejectedValue = "***MASKED***";
        }
        return new ValidationError(fieldName, rejectedValue, fieldError.getDefaultMessage());
    }
}
