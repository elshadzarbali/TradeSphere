package com.tradesphere.tradingservice.config;

import com.tradesphere.tradingservice.client.wallet.alternative.WalletClientErrorHandler;
import com.tradesphere.tradingservice.client.wallet.alternative.WalletHttpExchangeClient;
import com.tradesphere.tradingservice.exception.DownstreamServiceUnavailableException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;

/**
 * Configures plain and Eureka load-balanced RestClient builders as well as
 * the Spring 6 declarative WalletHttpExchangeClient proxy.
 */
@Configuration
public class RestClientConfig {

    public static final String WALLET_REST_CLIENT = "walletHttpRestClient";

    @Bean
    @Primary
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder().requestFactory(createRequestFactory());
    }

    @Bean
    @LoadBalanced
    public RestClient.Builder loadBalancedRestClientBuilder() {
        return RestClient.builder().requestFactory(createRequestFactory());
    }

    @Bean(name = WALLET_REST_CLIENT)
    public RestClient walletRestClient(
            @Qualifier("loadBalancedRestClientBuilder") RestClient.Builder builder,
            WalletClientErrorHandler errorHandler) {
        return builder
                .baseUrl("http://wallet-service")
                .requestInterceptor(networkTimeoutTranslatorInterceptor("wallet-service"))
                .defaultStatusHandler(HttpStatusCode::isError, errorHandler::handleError)
                .build();
    }

    @Bean
    public WalletHttpExchangeClient walletHttpExchangeClient(
            @Qualifier(WALLET_REST_CLIENT) RestClient walletRestClient) {
        HttpServiceProxyFactory factory = HttpServiceProxyFactory
                .builderFor(RestClientAdapter.create(walletRestClient))
                .build();
        return factory.createClient(WalletHttpExchangeClient.class);
    }

    private JdkClientHttpRequestFactory createRequestFactory() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();

        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(5));
        return factory;
    }

    private ClientHttpRequestInterceptor networkTimeoutTranslatorInterceptor(String serviceName) {
        return (request, body, execution) -> {
            try {
                return execution.execute(request, body);
            } catch (ResourceAccessException ex) {
                throw new DownstreamServiceUnavailableException(
                        serviceName,
                        serviceName + " connection or read timeout: " + ex.getMessage(),
                        Map.of("uri", request.getURI().toString())
                );
            }
        };
    }
}
