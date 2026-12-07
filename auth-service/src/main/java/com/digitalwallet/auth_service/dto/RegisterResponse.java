package com.digitalwallet.auth_service.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class RegisterResponse {

    private String userId;
    private String name;
    private String email;
    private Instant createdAt;
}