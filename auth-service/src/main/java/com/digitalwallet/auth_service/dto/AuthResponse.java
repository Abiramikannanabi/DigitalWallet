package com.digitalwallet.auth_service.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {

    private String userId;
    private String name;
    private String email;
    private String accessToken;
    private String tokenType;
    private long expiresIn;
}