package com.tradesphere.tradingservice.client.wallet;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tradesphere.tradingservice.client.wallet.dto.WalletErrorResponse;
import com.tradesphere.tradingservice.exception.WalletPaymentFailedException;
import com.tradesphere.tradingservice.exception.DownstreamServiceUnavailableException;
import feign.Response;
import feign.codec.ErrorDecoder;
import lombok.extern.slf4j.Slf4j;

import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
public class WalletErrorDecoder implements ErrorDecoder {

    private final ErrorDecoder defaultErrorDecoder = new Default();
    private final ObjectMapper objectMapper;

    public WalletErrorDecoder(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Exception decode(String methodKey, Response response) {
        if (response.body() == null) {
            return handleFallback(methodKey, response);
        }

        try (InputStream bodyIs = response.body().asInputStream()) {
            WalletErrorResponse walletError = objectMapper.readValue(bodyIs, WalletErrorResponse.class);
            log.warn("Wallet Service returned error: [{}] {} - {}",
                    response.status(), walletError.errorCode(), walletError.detail());

            Map<String, Object> metadata = new LinkedHashMap<>();
            metadata.put("httpStatus", response.status());
            if (walletError.errorCode() != null) {
                metadata.put("walletErrorCode", walletError.errorCode());
            }
            if (walletError.title() != null) {
                metadata.put("walletErrorTitle", walletError.title());
            }

            String message = (walletError.detail() != null && !walletError.detail().isBlank())
                    ? walletError.detail()
                    : "Unknown error from Wallet Service";

            // Ambiguous: 5xx server error or 408 Request Timeout
            if (isAmbiguousStatus(response.status())) {
                return new DownstreamServiceUnavailableException(
                        "wallet-service",
                        "Wallet Service failed to confirm transaction: " + message,
                        metadata
                );
            }

            // Definite: 4xx business rejection (400, 404, 422 və s.)
            return new WalletPaymentFailedException(message, metadata);
        } catch (Exception e) {
            log.error("Failed to decode Wallet Service error response (status={})", response.status(), e);
            return handleFallback(methodKey, response);
        }
    }

    private Exception handleFallback(String methodKey, Response response) {
        int status = response.status();
        Map<String, Object> metadata = Map.of("httpStatus", status);

        if (isAmbiguousStatus(status)) {
            return new DownstreamServiceUnavailableException(
                    "wallet-service",
                    "Wallet Service is currently unavailable",
                    metadata
            );
        }

        if (status >= 400 && status < 500) {
            return new WalletPaymentFailedException(
                    "Wallet Service rejected the request with HTTP " + status,
                    metadata
            );
        }

        return defaultErrorDecoder.decode(methodKey, response);
    }

    private boolean isAmbiguousStatus(int status) {
        return status >= 500 || status == 408;
    }
}
