package com.digitalwallet.auth_service.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class UserLookupResponse {

    private String userId;
    private String name;
    private String email;
}