package com.zelvira.wagateway.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import java.util.List;

@Data
@AllArgsConstructor
public class JwtResponse {
    private String token;
    private Long id;
    private String username;
    private String email;
    private String role;
    private List<String> accessibleMenus;
    private Boolean termsAccepted;
    private String tierName;
    private String phoneNumber;
    private String organizationName;
    private Boolean isEmailVerified;

    public JwtResponse(String token, Long id, String username, String email, String role, List<String> accessibleMenus) {
        this(token, id, username, email, role, accessibleMenus, false, "Free", null, null, false);
    }

    public JwtResponse(String token, Long id, String username, String email, String role,
                       List<String> accessibleMenus, Boolean termsAccepted, String tierName) {
        this(token, id, username, email, role, accessibleMenus, termsAccepted, tierName, null, null, false);
    }
}
