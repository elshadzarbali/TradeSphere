package com.tradesphere.tradingservice.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Value("${tradesphere.openapi.gateway-url:http://localhost:8080}")
    private String gatewayUrl;

    @Value("${tradesphere.openapi.direct-url:http://localhost:8082}")
    private String directUrl;

    @Bean
    public OpenAPI tradingServiceOpenAPI() {
        Server gatewayServer = new Server()
                .url(gatewayUrl)
                .description("API Gateway (Recommended)");

        Server directServer = new Server()
                .url(directUrl)
                .description("Direct Trading Service API");

        return new OpenAPI()
                .info(new Info()
                        .title("TradeSphere — Trading Service API")
                        .description("Order execution, spot portfolio positions, and Saga settlement endpoints.")
                        .version("v1.0.0")
                        .contact(new Contact()
                                .name("TradeSphere Team")
                                .email("dev@example.com")
                        )
                )
                .servers(List.of(gatewayServer, directServer));
    }
}
