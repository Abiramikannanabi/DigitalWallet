package com.digitalwallet.auth_service.service;

import com.digitalwallet.auth_service.model.RevokedToken;
import com.digitalwallet.auth_service.repository.RevokedTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class TokenRevocationService {

    private final RevokedTokenRepository revokedTokenRepository;

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(
                    token.getBytes(StandardCharsets.UTF_8)
            );
            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    public Mono<RevokedToken> revokeToken(String token, Instant expiresAt) {

        String tokenHash = hashToken(token);

        RevokedToken revokedToken = new RevokedToken(
                tokenHash,
                expiresAt
        );

        return revokedTokenRepository.save(revokedToken);
    }

    public Mono<Boolean> isTokenRevoked(String token) {

        String tokenHash = hashToken(token);

        return revokedTokenRepository.existsById(tokenHash);
    }
}