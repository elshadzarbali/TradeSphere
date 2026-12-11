package com.tradesphere.tradingservice.client.wallet.alternative;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tradesphere.tradingservice.client.wallet.dto.WalletErrorResponse;
import com.tradesphere.tradingservice.exception.DownstreamServiceUnavailableException;
import com.tradesphere.tradingservice.exception.WalletPaymentFailedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Shared RFC 9457 error response mapper for RestClient and @HttpExchange wallet clients.
 * Mirrors WalletErrorDecoder semantics: maps 5xx/408 to DownstreamServiceUnavailableException
 * and 4xx business rejections to WalletPaymentFailedException with structured metadata.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class WalletClientErrorHandler {

    private final ObjectMapper objectMapper;

    public void handleError(HttpRequest request, ClientHttpResponse response) throws IOException {
        int statusCode = response.getStatusCode().value();

        try (InputStream bodyIs = response.getBody()) {
            WalletErrorResponse walletError = objectMapper.readValue(bodyIs, WalletErrorResponse.class);
            log.warn("Wallet Service returned error: [{}] {} - {}",
                    statusCode, walletError.errorCode(), walletError.detail());

            Map<String, Object> metadata = new LinkedHashMap<>();
            metadata.put("httpStatus", statusCode);
            if (walletError.errorCode() != null) {
                metadata.put("walletErrorCode", walletError.errorCode());
            }
            if (walletError.title() != null) {
                metadata.put("walletErrorTitle", walletError.title());
            }

            String message = (walletError.detail() != null && !walletError.detail().isBlank())
                    ? walletError.detail()
                    : "Unknown error from Wallet Service";

            if (isAmbiguousStatus(statusCode)) {
                throw new DownstreamServiceUnavailableException(
                        "wallet-service",
                        "Wallet Service failed to confirm transaction: " + message,
                        metadata
                );
            }

            throw new WalletPaymentFailedException(message, metadata);
        } catch (DownstreamServiceUnavailableException | WalletPaymentFailedException ex) {
            throw ex;
        } catch (Exception parseEx) {
            log.error("Failed to decode Wallet Service error response (status={})", statusCode, parseEx);
            handleFallback(statusCode);
        }
    }

    private void handleFallback(int statusCode) {
        Map<String, Object> metadata = Map.of("httpStatus", statusCode);
        if (isAmbiguousStatus(statusCode)) {
            throw new DownstreamServiceUnavailableException(
                    "wallet-service",
                    "Wallet Service is currently unavailable",
                    metadata
            );
        }

        HttpStatus resolved = HttpStatus.resolve(statusCode);
        String reason = (resolved != null) ? resolved.getReasonPhrase() : "HTTP Error";
        throw new WalletPaymentFailedException(
                "Wallet Service request failed with HTTP " + statusCode + " (" + reason + ")",
                metadata
        );
    }

    private boolean isAmbiguousStatus(int statusCode) {
        return statusCode >= 500 || statusCode == 408;
    }
}
