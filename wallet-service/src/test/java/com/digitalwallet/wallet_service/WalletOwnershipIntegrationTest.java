
package com.digitalwallet.wallet_service;

import com.digitalwallet.wallet_service.client.AuthClient;
import com.digitalwallet.wallet_service.controller.WalletController;
import com.digitalwallet.wallet_service.model.Wallet;
import com.digitalwallet.wallet_service.service.WalletService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.server.WebFilter;

import reactor.core.publisher.Mono;

import java.time.Instant;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WalletOwnershipIntegrationTest {

    @Mock
    private WalletService walletService;

    @Mock
    private AuthClient authClient;

    @InjectMocks
    private WalletController walletController;

    private WebTestClient webTestClient;

    private final String authenticatedUserId = "authenticated-user-123";

    @BeforeEach
    void setUp() {

        WebFilter identityFilter = (exchange, chain) -> {

            if ("Bearer valid-test-token".equals(
                    exchange.getRequest()
                            .getHeaders()
                            .getFirst("Authorization"))) {

                exchange.getAttributes().put(
                        "authenticatedUserId",
                        authenticatedUserId
                );
            }

            return chain.filter(exchange);
        };

        webTestClient = WebTestClient
                .bindToController(walletController)
                .webFilter(identityFilter)
                .build();
    }

    @Test
    void createWallet_shouldUseAuthenticatedUserId_notClientSuppliedUserId() {

        String forgedUserId = "attacker-user-999";

        Wallet wallet = new Wallet(
                "wallet-1",
                authenticatedUserId,
                0L,
                Instant.now(),
                Instant.now()
        );

        when(walletService.createWallet(authenticatedUserId))
                .thenReturn(Mono.just(wallet));

        webTestClient
                .post()
                .uri("/api/wallets")
                .header("Authorization", "Bearer valid-test-token")
                .header("X-User-Id", forgedUserId)
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.userId").isEqualTo(authenticatedUserId);

        verify(walletService).createWallet(authenticatedUserId);

        verify(walletService, never()).createWallet(forgedUserId);
    }

    @Test
    void getMyWallet_shouldUseAuthenticatedUserId_notClientSuppliedUserId() {

        String forgedUserId = "attacker-user-999";

        Wallet wallet = new Wallet(
                "wallet-1",
                authenticatedUserId,
                50000L,
                Instant.now(),
                Instant.now()
        );

        when(walletService.getWallet(authenticatedUserId))
                .thenReturn(Mono.just(wallet));

        webTestClient
                .get()
                .uri("/api/wallets/me")
                .header("Authorization", "Bearer valid-test-token")
                .header("X-User-Id", forgedUserId)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.userId").isEqualTo(authenticatedUserId)
                .jsonPath("$.balanceInPaise").isEqualTo(50000);

        verify(walletService).getWallet(authenticatedUserId);

        verify(walletService, never()).getWallet(forgedUserId);
    }
    @Test
    void getMyWallet_shouldReturnUnauthorized_whenTokenIsMissing() {

        webTestClient
                .get()
                .uri("/api/wallets/me")
                .exchange()
                .expectStatus().isUnauthorized();

        verifyNoInteractions(walletService);
    }
    @Test
    void getMyWallet_shouldReturnUnauthorized_whenTokenIsInvalid() {

        webTestClient
                .get()
                .uri("/api/wallets/me")
                .header("Authorization", "Bearer invalid-test-token")
                .exchange()
                .expectStatus().isUnauthorized();

        verifyNoInteractions(walletService);
    }
}

