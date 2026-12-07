
package com.digitalwallet.wallet_service.client;

import com.digitalwallet.wallet_service.dto.UserLookupResponse;
import com.digitalwallet.wallet_service.exception.ReceiverNotFoundException;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class AuthClient {

    private final WebClient.Builder webClientBuilder;

    // Find user by email
    public Mono<UserLookupResponse> getUserByEmail(
            String email,
            String accessToken) {

        return webClientBuilder
                .baseUrl("http://localhost:8081")
                .build()
                .get()
                .uri("/api/auth/users/by-email/{email}", email)
                .headers(headers -> headers.setBearerAuth(accessToken))
                .retrieve()
                .bodyToMono(UserLookupResponse.class)
                .onErrorMap(
                        WebClientResponseException.NotFound.class,
                        ex -> new ReceiverNotFoundException(email)
                );
    }

    // Find user by ID
    public Mono<UserLookupResponse> getUserById(
            String userId,
            String accessToken) {

        return webClientBuilder
                .baseUrl("http://localhost:8081")
                .build()
                .get()
                .uri("/api/auth/users/{userId}", userId)
                .headers(headers -> headers.setBearerAuth(accessToken))
                .retrieve()
                .bodyToMono(UserLookupResponse.class);
    }

}
