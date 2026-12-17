package com.zelvira.wagateway.controller;

import com.zelvira.wagateway.entity.AppSetting;
import com.zelvira.wagateway.entity.Role;
import com.zelvira.wagateway.entity.User;
import com.zelvira.wagateway.repository.AppSettingRepository;
import com.zelvira.wagateway.repository.UserRepository;
import com.zelvira.wagateway.service.CurrentUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@Tag(name = "Terms & Conditions", description = "Manage and accept Terms & Conditions")
public class TermsController {

    private static final String TERMS_KEY = "TERMS_AND_CONDITIONS_HTML";
    private static final String DEFAULT_TERMS_HTML = """
            <h3>Syarat &amp; Ketentuan Penggunaan Zelvira WA Gateway</h3>
            <p>Dengan mendaftar dan menggunakan layanan <strong>Zelvira WA Gateway</strong>, Anda menyetujui ketentuan berikut:</p>
            <ul>
              <li>Pengguna bertanggung jawab penuh atas konten pesan yang dikirim melalui WhatsApp.</li>
              <li>Dilarang menggunakan layanan untuk spam, penipuan, phishing, atau aktivitas melanggar hukum.</li>
              <li>Kuota pesan bulanan dihitung sejak tanggal 1 hingga akhir bulan dan akan direset otomatis setiap tanggal 1 bulan berikutnya.</li>
              <li>Jika kuota pesan bulanan habis, pengiriman pesan akan dihentikan sementara hingga reset bulan berikutnya atau setelah melakukan upgrade paket melalui Midtrans.</li>
              <li>PT. Zelvira Global Indonesia tidak bertanggung jawab atas pemblokiran akun WhatsApp akibat pelanggaran kebijakan WhatsApp oleh pengguna.</li>
            </ul>
            """;

    @Autowired
    private AppSettingRepository appSettingRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CurrentUserService currentUserService;

    @GetMapping("/api/auth/terms")
    @Operation(summary = "Get active Terms & Conditions HTML (public)")
    public ResponseEntity<Map<String, Object>> getTerms() {
        String html = appSettingRepository.findFirstBySettingKeyAndOrganizationIsNull(TERMS_KEY)
                .map(AppSetting::getSettingValue)
                .filter(v -> v != null && !v.isBlank())
                .orElse(DEFAULT_TERMS_HTML);
        return ResponseEntity.ok(Map.of("contentHtml", html));
    }

    @PutMapping("/api/v1/admin/terms")
    @Operation(summary = "Update Terms & Conditions HTML (Super Admin only)")
    public ResponseEntity<?> updateTerms(@RequestBody Map<String, String> body) {
        User currentUser = currentUserService.getCurrentUser();
        if (currentUser.getRole() != Role.ROLE_SUPER_ADMIN) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "Hanya Super Admin yang dapat mengubah Syarat & Ketentuan."));
        }
        String contentHtml = body.getOrDefault("contentHtml", "");
        AppSetting setting = appSettingRepository.findFirstBySettingKeyAndOrganizationIsNull(TERMS_KEY)
                .orElseGet(() -> {
                    AppSetting s = new AppSetting();
                    s.setSettingKey(TERMS_KEY);
                    s.setOrganization(null);
                    return s;
                });
        setting.setSettingValue(contentHtml);
        appSettingRepository.save(setting);
        return ResponseEntity.ok(Map.of("status", "ok", "contentHtml", contentHtml));
    }

    @PostMapping("/api/v1/users/accept-terms")
    @Operation(summary = "Mark current user as having accepted Terms & Conditions")
    public ResponseEntity<?> acceptTerms() {
        User currentUser = currentUserService.getCurrentUser();
        currentUser.setTermsAccepted(true);
        currentUser.setTermsAcceptedAt(LocalDateTime.now());
        userRepository.save(currentUser);
        return ResponseEntity.ok(Map.of("status", "ok", "termsAccepted", true));
    }
}
