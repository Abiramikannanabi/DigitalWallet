package com.digitalwallet.auth_service.service;

import com.digitalwallet.auth_service.dto.RegisterRequest;
import com.digitalwallet.auth_service.model.User;
import com.digitalwallet.auth_service.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import com.digitalwallet.auth_service.dto.LoginRequest;
import com.digitalwallet.auth_service.dto.AuthResponse;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TokenRevocationService tokenRevocationService;

    public Mono<User> register(RegisterRequest request) {

        return userRepository.existsByEmail(request.getEmail())
                .flatMap(exists -> {

                    if (exists) {
                        return Mono.error(
                                new RuntimeException("Email already registered")
                        );
                    }

                    User user = new User();

                    user.setName(request.getName());
                    user.setEmail(request.getEmail());
                    user.setPasswordHash(
                            passwordEncoder.encode(request.getPassword())
                    );
                    user.setCreatedAt(Instant.now());

                    return userRepository.save(user);
                });
    }
    public Mono<AuthResponse> login(LoginRequest request) {

        return userRepository.findByEmail(request.getEmail())
                .switchIfEmpty(Mono.error(
                        new RuntimeException("Invalid email or password")
                ))
                .flatMap(user -> {

                    if (!passwordEncoder.matches(
                            request.getPassword(),
                            user.getPasswordHash())) {

                        return Mono.error(
                                new RuntimeException("Invalid email or password")
                        );
                    }

                    String token = jwtService.generateToken(
                            user.getId(),
                            user.getEmail()
                    );

                    AuthResponse response = new AuthResponse(
                            user.getId(),
                            user.getName(),
                            user.getEmail(),
                            token,
                            "Bearer",
                            3600
                    );
                    return Mono.just(response);
                });
    }
    public Mono<Void> logout(String token) {

        return Mono.fromCallable(() ->
                        jwtService.extractExpiration(token)
                )
                .flatMap(expiration ->
                        tokenRevocationService
                                .revokeToken(token, expiration)
                )
                .then();
    }
}