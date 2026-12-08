package com.digitalwallet.auth_service.controller;

import com.digitalwallet.auth_service.dto.*;
import com.digitalwallet.auth_service.repository.UserRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import com.digitalwallet.auth_service.service.UserService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;
    private final UserRepository userRepository;
    @PostMapping("/register")
    public Mono<ResponseEntity<RegisterResponse>> register(
            @Valid @RequestBody RegisterRequest request) {

        return userService.register(request)
                .map(user -> {
                    RegisterResponse response = new RegisterResponse(
                            user.getId(),
                            user.getName(),
                            user.getEmail(),
                            user.getCreatedAt()
                    );

                    return ResponseEntity
                            .status(HttpStatus.CREATED)
                            .body(response);
                });
    }
    @PostMapping("/login")
    public Mono<ResponseEntity<AuthResponse>> login(
            @Valid @RequestBody LoginRequest request) {

        return userService.login(request)
                .map(ResponseEntity::ok);
    }
    @GetMapping("/me")
    public Mono<ResponseEntity<String>> me(
            @AuthenticationPrincipal String userId) {

        return Mono.just(ResponseEntity.ok(
                "Authenticated user ID: " + userId
        ));
    }
    @PostMapping("/logout")
    public Mono<ResponseEntity<String>> logout(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authHeader) {

        String token = authHeader.substring(7);

        return userService.logout(token)
                .thenReturn(ResponseEntity.ok("Logged out successfully"));
    }
    @GetMapping("/users/by-email/{email}")
    public Mono<ResponseEntity<UserLookupResponse>> getUserByEmail(
            @PathVariable String email) {

        return userRepository.findByEmail(email)
                .map(user -> new UserLookupResponse(
                        user.getId(),
                        user.getName(),
                        user.getEmail()
                ))
                .map(ResponseEntity::ok)
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
    @GetMapping("/users/{userId}")
    public Mono<ResponseEntity<UserLookupResponse>> getUserById(
            @PathVariable String userId) {

        return userRepository.findById(userId)
                .map(user -> new UserLookupResponse(
                        user.getId(),
                        user.getName(),
                        user.getEmail()
                ))
                .map(ResponseEntity::ok)
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
    @GetMapping("/validate")
    public Mono<ResponseEntity<AuthenticatedUserResponse>> validate(
            @AuthenticationPrincipal String userId) {

        return Mono.just(
                ResponseEntity.ok(
                        new AuthenticatedUserResponse(userId)
                )
        );
    }
}