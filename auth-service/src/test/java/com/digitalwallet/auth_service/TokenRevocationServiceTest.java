
package com.digitalwallet.auth_service;

import com.digitalwallet.auth_service.model.RevokedToken;
import com.digitalwallet.auth_service.repository.RevokedTokenRepository;

import com.digitalwallet.auth_service.service.TokenRevocationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;


import java.time.Instant;

import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TokenRevocationServiceTest {

    @Mock
    private RevokedTokenRepository revokedTokenRepository;

    @InjectMocks
    private TokenRevocationService tokenRevocationService;

    @Test
    void isTokenRevoked_shouldReturnTrue_whenTokenIsRevoked() {

        String token = "test-jwt-token";

        String expectedHash = "a3f1a3a6a0c8d1c9";

        when(revokedTokenRepository.existsById(anyString()))
                .thenReturn(Mono.just(true));

        StepVerifier.create(
                        tokenRevocationService.isTokenRevoked(token))
                .expectNext(true)
                .verifyComplete();

        verify(revokedTokenRepository).existsById(anyString());
    }

    @Test
    void isTokenRevoked_shouldReturnFalse_whenTokenIsNotRevoked() {

        String token = "another-jwt-token";

        when(revokedTokenRepository.existsById(anyString()))
                .thenReturn(Mono.just(false));

        StepVerifier.create(
                        tokenRevocationService.isTokenRevoked(token)
                )
                .expectNext(false)
                .verifyComplete();

        verify(revokedTokenRepository).existsById(anyString());
    }
    @Test
    void revokeToken_shouldSaveHashedTokenWithExpiration() {

        String token = "test-jwt-token";
        Instant expiration = Instant.now().plusSeconds(3600);

        when(revokedTokenRepository.save(any()))
                .thenAnswer(invocation ->
                        Mono.just(invocation.getArgument(0))
                );

        StepVerifier.create(
                        tokenRevocationService.revokeToken(token, expiration)
                )
                .expectNextCount(1)
                .verifyComplete();

        ArgumentCaptor<RevokedToken> captor =
                ArgumentCaptor.forClass(RevokedToken.class);

        verify(revokedTokenRepository).save(captor.capture());

        RevokedToken savedToken = captor.getValue();

        assertNotEquals(token, savedToken.getId());

        // SHA-256 produces a 64-character hexadecimal hash
        assertEquals(64, savedToken.getId().length());

        // Expiration must be preserved
        assertEquals(expiration, savedToken.getExpiresAt());
    }
}
