
package com.digitalwallet.wallet_service.security;

import com.digitalwallet.wallet_service.dto.AuthenticatedUserResponse;
import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;

import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationWebFilter implements WebFilter {

    private final WebClient.Builder webClientBuilder;

    @Value("${auth-service.base-url}")
    private String authServiceUrl;

    @Override
    public Mono<Void> filter(
            ServerWebExchange exchange,
            WebFilterChain chain) {

        String authHeader = exchange.getRequest()
                .getHeaders()
                .getFirst(HttpHeaders.AUTHORIZATION);

        if (authHeader == null ||
                !authHeader.startsWith("Bearer ") ||
                authHeader.substring(7).isBlank()) {

            return unauthorized(exchange);
        }

        String token = authHeader.substring(7);

        Mono<AuthenticatedUserResponse> validation =
                webClientBuilder
                        .baseUrl(authServiceUrl)
                        .build()
                        .get()
                        .uri("/api/auth/validate")
                        .headers(headers ->
                                headers.setBearerAuth(token))
                        .retrieve()
                        .bodyToMono(AuthenticatedUserResponse.class)
                        .onErrorMap(
                                WebClientRequestException.class,
                                ex -> new AuthServiceUnavailableException()
                        )
                        .onErrorMap(
                                WebClientResponseException.class,
                                ex -> {
                                    if (ex.getStatusCode().value() == 401 ||
                                            ex.getStatusCode().value() == 403) {
                                        return new InvalidTokenException();
                                    }
                                    return new AuthServiceUnavailableException();
                                }
                        );

        return validation
                .flatMap(user -> {

                    // Store authenticated identity in request attributes.
                    exchange.getAttributes().put(
                            "authenticatedUserId",
                            user.getUserId()
                    );

                    return chain.filter(exchange);
                })
                .onErrorResume(
                        InvalidTokenException.class,
                        ex -> unauthorized(exchange)
                )
                .onErrorResume(
                        AuthServiceUnavailableException.class,
                        ex -> serviceUnavailable(exchange)
                );
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        return exchange.getResponse().setComplete();
    }

    private Mono<Void> serviceUnavailable(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(
                HttpStatus.SERVICE_UNAVAILABLE
        );
        return exchange.getResponse().setComplete();
    }

    private static class InvalidTokenException
            extends RuntimeException {
    }

    private static class AuthServiceUnavailableException
            extends RuntimeException {
    }

    
}
