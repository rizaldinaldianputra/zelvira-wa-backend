package com.zelvira.wagateway.dto;

import lombok.Data;

@Data
public class WaOtpVerifyRequest {
    private String phoneNumber;
    private String otp;
}
