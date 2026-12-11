package com.tradesphere.tradingservice.exception;

import com.tradesphere.tradingservice.exception.model.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.util.Collections;
import java.util.Map;

@Getter
public abstract class BaseDomainException extends RuntimeException {

    private final String errorCode;
    private final String title;
    private final HttpStatus httpStatus;
    private final transient Map<String, Object> properties;

    protected BaseDomainException(ErrorCode errorCode, String message, Map<String, Object> properties) {
        super(message);
        this.errorCode = errorCode.getCode();
        this.title = errorCode.getTitle();
        this.httpStatus = errorCode.getHttpStatus();
        this.properties = (properties != null && !properties.isEmpty()) ? Map.copyOf(properties) : Collections.emptyMap();
    }

    public Map<String, Object> getProperties() {
        return Collections.unmodifiableMap(this.properties);
    }
}
