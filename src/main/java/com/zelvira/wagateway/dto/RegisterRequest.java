package com.zelvira.wagateway.dto;

import lombok.Data;

@Data
public class RegisterRequest {
    private String username;
    private String email;
    private String password;
    private String organizationName;
    private String phoneNumber;
    private String tier;
    private Boolean termsAccepted;
}
