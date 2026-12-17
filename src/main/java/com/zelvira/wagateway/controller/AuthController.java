package com.zelvira.wagateway.controller;

import com.zelvira.wagateway.dto.JwtResponse;
import com.zelvira.wagateway.dto.LoginRequest;
import com.zelvira.wagateway.dto.RegisterRequest;
import com.zelvira.wagateway.dto.EmailOtpVerifyRequest;
import com.zelvira.wagateway.dto.WaLoginRequest;
import com.zelvira.wagateway.dto.WaOtpVerifyRequest;
import com.zelvira.wagateway.entity.Role;
import com.zelvira.wagateway.entity.User;
import com.zelvira.wagateway.repository.UserRepository;
import com.zelvira.wagateway.security.CustomUserDetails;
import com.zelvira.wagateway.security.JwtUtil;
import com.zelvira.wagateway.service.AuthService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Value("${app.frontend.url:http://localhost:3000}")
    private String frontendUrl;

    @Value("${google.oauth.client-id:}")
    private String googleClientId;

    @Value("${google.oauth.client-secret:}")
    private String googleClientSecret;

    @Value("${google.oauth.redirect-uri:http://localhost:8080/api/auth/google/callback}")
    private String googleRedirectUri;

    private final RestTemplate restTemplate = new RestTemplate();

    @PostMapping("/login")
    public ResponseEntity<?> authenticateUser(@RequestBody LoginRequest loginRequest) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(loginRequest.getUsername(), loginRequest.getPassword()));

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = jwtUtil.generateJwtToken(authentication);

        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        User user = userDetails.getUser();

        return ResponseEntity.ok(new JwtResponse(jwt,
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getRole().name(),
                user.getRole() == Role.ROLE_SUPER_ADMIN ? Arrays.asList("ALL")
                        : (user.getTier() != null ? user.getTier().getAccessibleMenus() : Collections.emptyList()),
                Boolean.TRUE.equals(user.getTermsAccepted()),
                user.getTier() != null ? user.getTier().getName() : "Free"));
    }

    @PostMapping("/register")
    public ResponseEntity<?> registerUser(@RequestBody RegisterRequest registerRequest) {
        User registeredUser = authService.registerUser(registerRequest);
        return ResponseEntity.ok("User registered successfully! Assigned tier: " + registeredUser.getTier().getName());
    }

    @PostMapping("/verify-email")
    public ResponseEntity<?> verifyEmail(@RequestBody EmailOtpVerifyRequest request) {
        boolean success = authService.verifyEmailOtp(request.getEmail(), request.getOtp());
        if (success) {
            return ResponseEntity.ok("Email verified successfully");
        }
        throw new RuntimeException("Invalid or expired OTP");
    }

    @PostMapping("/login/wa/request")
    public ResponseEntity<?> requestWaLogin(@RequestBody WaLoginRequest request) {
        authService.requestWaLoginOtp(request.getPhoneNumber());
        return ResponseEntity.ok("WhatsApp OTP sent successfully");
    }

    @PostMapping("/login/wa/verify")
    public ResponseEntity<?> verifyWaLogin(@RequestBody WaOtpVerifyRequest request) {
        User user = authService.verifyWaLoginOtp(request.getPhoneNumber(), request.getOtp());

        // Generate JWT for the user manually
        CustomUserDetails userDetails = new CustomUserDetails(user);
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(userDetails, null,
                userDetails.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = jwtUtil.generateJwtToken(authentication);

        return ResponseEntity.ok(new JwtResponse(jwt,
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getRole().name(),
                user.getRole() == Role.ROLE_SUPER_ADMIN ? Arrays.asList("ALL")
                        : (user.getTier() != null ? user.getTier().getAccessibleMenus() : Collections.emptyList()),
                Boolean.TRUE.equals(user.getTermsAccepted()),
                user.getTier() != null ? user.getTier().getName() : "Free"));
    }

    @GetMapping("/google/start")
    public void googleStart(HttpServletResponse response) throws IOException {
        if (googleClientId == null || googleClientId.trim().isEmpty()) {
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "GOOGLE_CLIENT_ID is not configured");
            return;
        }
        String url = "https://accounts.google.com/o/oauth2/v2/auth"
                + "?client_id=" + URLEncoder.encode(googleClientId, StandardCharsets.UTF_8)
                + "&redirect_uri=" + URLEncoder.encode(googleRedirectUri, StandardCharsets.UTF_8)
                + "&response_type=code"
                + "&scope=" + URLEncoder.encode("openid email profile", StandardCharsets.UTF_8)
                + "&access_type=offline"
                + "&prompt=select_account";
        response.sendRedirect(url);
    }

    @GetMapping("/google/callback")
    public void googleCallback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String error,
            HttpServletResponse response) throws IOException {
        String baseRedirect = (frontendUrl != null ? frontendUrl.replaceAll("/+$", "") : "http://localhost:3000") + "/login";

        if (error != null && !error.isEmpty()) {
            response.sendRedirect(baseRedirect + "?error=" + URLEncoder.encode(error, StandardCharsets.UTF_8));
            return;
        }
        if (code == null || code.isEmpty() || googleClientId.isEmpty() || googleClientSecret.isEmpty()) {
            response.sendRedirect(baseRedirect + "?error=google_oauth_not_configured");
            return;
        }

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("code", code);
            form.add("client_id", googleClientId);
            form.add("client_secret", googleClientSecret);
            form.add("redirect_uri", googleRedirectUri);
            form.add("grant_type", "authorization_code");

            HttpEntity<MultiValueMap<String, String>> tokenReq = new HttpEntity<>(form, headers);
            @SuppressWarnings("unchecked")
            Map<String, Object> tokenRes = restTemplate.postForObject("https://oauth2.googleapis.com/token", tokenReq, Map.class);
            if (tokenRes == null || tokenRes.get("access_token") == null) {
                response.sendRedirect(baseRedirect + "?error=google_token_exchange_failed");
                return;
            }

            String accessToken = String.valueOf(tokenRes.get("access_token"));
            HttpHeaders userHeaders = new HttpHeaders();
            userHeaders.setBearerAuth(accessToken);
            HttpEntity<Void> userEntity = new HttpEntity<>(userHeaders);

            @SuppressWarnings("unchecked")
            ResponseEntity<Map> infoResp = restTemplate.exchange(
                    "https://www.googleapis.com/oauth2/v2/userinfo", HttpMethod.GET, userEntity, Map.class);
            Map<?, ?> gUser = infoResp.getBody();
            if (gUser == null || gUser.get("email") == null) {
                response.sendRedirect(baseRedirect + "?error=google_email_missing");
                return;
            }

            String email = String.valueOf(gUser.get("email"));
            String name = gUser.get("name") != null ? String.valueOf(gUser.get("name")) : "";
            User user = authService.upsertGoogleUser(email, name);

            CustomUserDetails userDetails = new CustomUserDetails(user);
            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    userDetails, null, userDetails.getAuthorities());
            SecurityContextHolder.getContext().setAuthentication(authentication);
            String jwt = jwtUtil.generateJwtToken(authentication);

            response.sendRedirect(baseRedirect + "?token=" + URLEncoder.encode(jwt, StandardCharsets.UTF_8));
        } catch (Exception e) {
            response.sendRedirect(baseRedirect + "?error=" + URLEncoder.encode("google_login_failed", StandardCharsets.UTF_8));
        }
    }

    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof CustomUserDetails userDetails)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Unauthorized");
        }
        User user = userDetails.getUser();
        String jwt = jwtUtil.generateJwtToken(authentication);
        return ResponseEntity.ok(new JwtResponse(jwt,
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getRole().name(),
                user.getRole() == Role.ROLE_SUPER_ADMIN ? Arrays.asList("ALL")
                        : (user.getTier() != null ? user.getTier().getAccessibleMenus() : Collections.emptyList()),
                Boolean.TRUE.equals(user.getTermsAccepted()),
                user.getTier() != null ? user.getTier().getName() : "Free",
                user.getPhoneNumber(),
                user.getOrganization() != null ? user.getOrganization().getName() : null,
                Boolean.TRUE.equals(user.getIsEmailVerified())));
    }

    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(Authentication authentication, @RequestBody Map<String, String> body) {
        if (authentication == null || !(authentication.getPrincipal() instanceof CustomUserDetails userDetails)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Unauthorized"));
        }
        String currentPassword = body.get("currentPassword");
        String newPassword = body.get("newPassword");
        if (newPassword == null || newPassword.trim().length() < 6) {
            return ResponseEntity.badRequest().body(Map.of("message", "Password baru minimal 6 karakter."));
        }
        User user = userRepository.findById(userDetails.getUser().getId())
                .orElseThrow(() -> new RuntimeException("User tidak ditemukan"));
        if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPassword())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Password lama tidak sesuai."));
        }
        user.setPassword(passwordEncoder.encode(newPassword.trim()));
        userRepository.save(user);
        return ResponseEntity.ok(Map.of("status", "ok", "message", "Password berhasil diperbarui!"));
    }
}
