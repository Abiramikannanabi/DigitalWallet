
package com.digitalwallet.auth_service;

import com.digitalwallet.auth_service.repository.UserRepository;
import com.digitalwallet.auth_service.model.RevokedToken;

import com.digitalwallet.auth_service.service.JwtService;
import com.digitalwallet.auth_service.service.TokenRevocationService;
import com.digitalwallet.auth_service.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.crypto.password.PasswordEncoder;

import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private TokenRevocationService tokenRevocationService;

    @InjectMocks
    private UserService userService;

    @Test
    void logout_shouldExtractExpirationAndRevokeToken() {

        String token = "test-jwt-token";
        Instant expiration = Instant.now().plusSeconds(3600);

        when(jwtService.extractExpiration(token))
                .thenReturn(expiration);

        when(tokenRevocationService.revokeToken(token, expiration))
                .thenReturn(Mono.just(
                        new RevokedToken("hashed-token", expiration)
                ));

        StepVerifier.create(userService.logout(token))
                .verifyComplete();

        verify(jwtService).extractExpiration(token);

        verify(tokenRevocationService)
                .revokeToken(token, expiration);
    }
    @Test
    void logout_shouldFail_whenExpirationExtractionFails() {

        String token = "invalid-jwt-token";

        when(jwtService.extractExpiration(token))
                .thenThrow(new RuntimeException("Invalid JWT"));

        StepVerifier.create(userService.logout(token))
                .expectError(RuntimeException.class)
                .verify();

        verify(jwtService).extractExpiration(token);

        verify(tokenRevocationService, never())
                .revokeToken(anyString(), any(Instant.class));
    }
}
