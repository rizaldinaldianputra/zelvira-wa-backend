package com.zelvira.wagateway.dto;

import lombok.Data;

@Data
public class EmailOtpVerifyRequest {
    private String email;
    private String otp;
}
