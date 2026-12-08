
package com.digitalwallet.notification_service.security;

import com.digitalwallet.notification_service.dto.AuthenticatedUserResponse;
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

        return webClientBuilder
                .baseUrl(authServiceUrl)
                .build()
                .get()
                .uri("/api/auth/validate")
                .headers(headers -> headers.setBearerAuth(token))
                .retrieve()
                .bodyToMono(AuthenticatedUserResponse.class)
                .flatMap(user -> {
                    exchange.getAttributes().put(
                            "authenticatedUserId",
                            user.getUserId()
                    );
                    return chain.filter(exchange);
                })
                .onErrorResume(WebClientResponseException.class, ex -> {
                    if (ex.getStatusCode().value() == 401 ||
                            ex.getStatusCode().value() == 403) {
                        return unauthorized(exchange);
                    }
                    return serviceUnavailable(exchange);
                })
                .onErrorResume(WebClientRequestException.class,
                        ex -> serviceUnavailable(exchange));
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
}
