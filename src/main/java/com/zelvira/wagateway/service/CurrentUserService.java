package com.zelvira.wagateway.service;

import com.zelvira.wagateway.entity.Organization;
import com.zelvira.wagateway.entity.User;
import com.zelvira.wagateway.security.CustomUserDetails;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class CurrentUserService {

    public User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof CustomUserDetails userDetails)) {
            throw new RuntimeException("Authenticated user is required.");
        }
        return userDetails.getUser();
    }

    public Organization getCurrentOrganization() {
        Organization organization = getCurrentUser().getOrganization();
        if (organization == null) {
            throw new RuntimeException("Authenticated user does not belong to an organization.");
        }
        return organization;
    }
}
