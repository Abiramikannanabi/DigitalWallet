
package com.digitalwallet.wallet_service;

import com.digitalwallet.wallet_service.security.JwtAuthenticationWebFilter;
import org.junit.jupiter.api.Test;

import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;

import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.io.IOException;
import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JwtAuthenticationWebFilterTest {

    @Test
    void filter_shouldReturn503_whenAuthServiceIsUnavailable() {

        // Simulate Auth Service connection failure.
        WebClientRequestException connectionError =
                new WebClientRequestException(
                        new IOException("Connection refused"),
                        HttpMethod.GET,
                        URI.create("http://localhost:8081/api/auth/validate"),
                        new HttpHeaders()
                );

        // Configure WebClient to always fail with a connection error.
        WebClient.Builder webClientBuilder = WebClient.builder()
                .exchangeFunction(request ->
                        Mono.error(connectionError)
                );

        JwtAuthenticationWebFilter filter =
                new JwtAuthenticationWebFilter(webClientBuilder);

        // Set the @Value property normally injected by Spring.
        ReflectionTestUtils.setField(
                filter,
                "authServiceUrl",
                "http://localhost:8081"
        );

        // Create a request containing a Bearer token.
        MockServerWebExchange exchange =
                MockServerWebExchange.from(
                        MockServerHttpRequest
                                .get("/api/wallets/me")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer valid-test-token"
                                )
                                .build()
                );

        // Simulate the remaining WebFlux filter chain.
        StepVerifier.create(
                filter.filter(exchange, ignored -> Mono.empty())
        ).verifyComplete();

        // Auth Service failure must produce HTTP 503.
        assertEquals(
                503,
                exchange.getResponse().getStatusCode().value()
        );
    }

    @Test
    void filter_shouldReturn401_whenAuthServiceRejectsToken() {

        WebClient.Builder webClientBuilder = WebClient.builder()
                .exchangeFunction(request ->
                        Mono.just(
                                ClientResponse.create(HttpStatus.UNAUTHORIZED)
                                        .build()
                        )
                );

        JwtAuthenticationWebFilter filter =
                new JwtAuthenticationWebFilter(webClientBuilder);

        ReflectionTestUtils.setField(
                filter,
                "authServiceUrl",
                "http://localhost:8081"
        );

        MockServerWebExchange exchange =
                MockServerWebExchange.from(
                        MockServerHttpRequest
                                .get("/api/wallets/me")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer invalid-test-token"
                                )
                                .build()
                );

        StepVerifier.create(
                filter.filter(exchange, ignored -> Mono.empty())
        ).verifyComplete();

        assertEquals(
                401,
                exchange.getResponse().getStatusCode().value()
        );
    }
}
