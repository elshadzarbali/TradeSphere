package com.tradesphere.tradingservice.exception;

import com.tradesphere.tradingservice.exception.model.ErrorCode;

import java.util.LinkedHashMap;
import java.util.Map;

public class DownstreamServiceUnavailableException extends BaseDomainException {

    public DownstreamServiceUnavailableException(String serviceName, String message, Map<String, Object> metadata) {
        super(
                ErrorCode.DOWNSTREAM_SERVICE_UNAVAILABLE,
                message,
                mergeMetadata(serviceName, metadata)
        );
    }

    private static Map<String, Object> mergeMetadata(String serviceName, Map<String, Object> metadata) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("downstreamService", serviceName);
        if (metadata != null) {
            result.putAll(metadata);
        }
        return result;
    }
}
