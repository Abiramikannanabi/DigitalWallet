
package com.digitalwallet.auth_service;

import com.digitalwallet.auth_service.service.TokenRevocationService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;

import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@SpringBootTest(
        classes = AuthServiceApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "jwt.secret=ThisIsATestSecretKeyAtLeast32BytesLong!",
                "jwt.expiration=3600000",
                "spring.mongodb.uri=mongodb://localhost:27017/auth_test"
        }
)
@AutoConfigureWebTestClient
class AuthLogoutIntegrationTest {

    @Autowired
    private WebTestClient webTestClient;

    @Autowired
    private com.digitalwallet.auth_service.service.JwtService jwtService;

    @MockitoBean
    private TokenRevocationService tokenRevocationService;

    private String token;

    private final AtomicBoolean revoked = new AtomicBoolean(false);

    @BeforeEach
    void setUp() {

        revoked.set(false);

        token = jwtService.generateToken(
                "test-user-123",
                "test@example.com"
        );

        when(tokenRevocationService.isTokenRevoked(anyString()))
                .thenAnswer(invocation ->
                        Mono.just(revoked.get())
                );

        when(tokenRevocationService.revokeToken(
                anyString(), any(Instant.class)))
                .thenAnswer(invocation -> {
                    revoked.set(true);

                    return Mono.just(
                            new com.digitalwallet.auth_service.model.RevokedToken(
                                    "test-hash",
                                    invocation.getArgument(1)
                            )
                    );
                });
    }

    @Test
    void logout_shouldRejectPreviouslyAuthenticatedToken() {

        // 1. Token should initially access protected endpoint
        webTestClient.get()
                .uri("/api/auth/me")
                .headers(headers ->
                        headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isOk();

        // 2. Logout
        webTestClient.post()
                .uri("/api/auth/logout")
                .headers(headers ->
                        headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isOk();

        // 3. Reuse the same token
        webTestClient.get()
                .uri("/api/auth/me")
                .headers(headers ->
                        headers.setBearerAuth(token))
                .exchange()
                .expectStatus().isUnauthorized();
    }
}
