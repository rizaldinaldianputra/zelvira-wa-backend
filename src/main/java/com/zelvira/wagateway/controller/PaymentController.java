package com.zelvira.wagateway.controller;

import com.zelvira.wagateway.entity.PaymentTransaction;
import com.zelvira.wagateway.entity.Tier;
import com.zelvira.wagateway.entity.User;
import com.zelvira.wagateway.repository.PaymentTransactionRepository;
import com.zelvira.wagateway.repository.TierRepository;
import com.zelvira.wagateway.repository.UserRepository;
import com.zelvira.wagateway.service.CurrentUserService;
import com.zelvira.wagateway.service.MidtransService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@Tag(name = "Payments", description = "Tier Upgrade & Midtrans Payment Integration")
public class PaymentController {

    @Autowired
    private TierRepository tierRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PaymentTransactionRepository paymentTransactionRepository;

    @Autowired
    private CurrentUserService currentUserService;

    @Autowired
    private MidtransService midtransService;

    @Value("${app.frontend.url:http://localhost:3000}")
    private String frontendUrl;

    @GetMapping("/api/v1/payments/plans")
    @Operation(summary = "List all available subscription tiers for upgrade")
    public List<Tier> getAvailablePlans() {
        return tierRepository.findAll();
    }

    @GetMapping("/api/v1/payments/config")
    @Operation(summary = "Get Midtrans Snap client key & mode")
    public Map<String, Object> getMidtransConfig() {
        return Map.of(
                "clientKey", midtransService.getClientKey(),
                "isProduction", midtransService.isProduction()
        );
    }

    @GetMapping("/api/v1/payments/history")
    @Operation(summary = "Get current user's payment transactions (auto-checks PENDING expiry/status)")
    public List<PaymentTransaction> getHistory() {
        User user = currentUserService.getCurrentUser();
        List<PaymentTransaction> list = paymentTransactionRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        for (PaymentTransaction tx : list) {
            if ("PENDING".equalsIgnoreCase(tx.getStatus())) {
                syncPendingTransaction(tx);
            }
        }
        return list;
    }

    @PostMapping("/api/v1/payments/upgrade")
    @Operation(summary = "Create Midtrans Snap transaction for upgrading user tier")
    public ResponseEntity<?> createUpgradePayment(@RequestBody Map<String, Object> body) {
        if (body.get("tierId") == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "tierId wajib diisi"));
        }

        Long targetTierId = Long.valueOf(body.get("tierId").toString());
        Tier targetTier = tierRepository.findById(targetTierId)
                .orElseThrow(() -> new RuntimeException("Tier tidak ditemukan"));

        User user = currentUserService.getCurrentUser();
        if (user.getTier() != null && user.getTier().getId().equals(targetTier.getId())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Anda sudah menggunakan paket ini."));
        }

        long price = targetTier.getPrice() != null ? targetTier.getPrice() : 0L;
        if (price <= 0) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", "Harga paket belum diatur atau Rp 0. Semua upgrade paket wajib melalui pembayaran Midtrans."
            ));
        }

        String orderId = "ZLV-" + user.getId() + "-" + targetTier.getId() + "-" + System.currentTimeMillis();
        String callbackUrl = frontendUrl + "/upgrade?order_id=" + orderId;

        Map<String, Object> snapResp = midtransService.createSnapTransaction(
                orderId,
                price,
                "Upgrade Paket " + targetTier.getName(),
                user.getUsername(),
                user.getEmail(),
                callbackUrl
        );

        String snapToken = snapResp.get("token") != null ? snapResp.get("token").toString() : null;
        String redirectUrl = snapResp.get("redirect_url") != null ? snapResp.get("redirect_url").toString() : null;

        PaymentTransaction tx = new PaymentTransaction();
        tx.setOrderId(orderId);
        tx.setUserId(user.getId());
        tx.setOrganizationId(user.getOrganization() != null ? user.getOrganization().getId() : null);
        tx.setTargetTierId(targetTier.getId());
        tx.setTargetTierName(targetTier.getName());
        tx.setAmount(price);
        tx.setStatus("PENDING");
        tx.setSnapToken(snapToken);
        tx.setRedirectUrl(redirectUrl);
        paymentTransactionRepository.save(tx);

        Map<String, Object> out = new HashMap<>();
        out.put("status", "PENDING");
        out.put("orderId", orderId);
        out.put("snapToken", snapToken);
        out.put("redirectUrl", redirectUrl);
        out.put("clientKey", midtransService.getClientKey());
        out.put("isProduction", midtransService.isProduction());
        out.put("amount", price);
        out.put("tierName", targetTier.getName());
        return ResponseEntity.ok(out);
    }

    @PostMapping("/api/v1/payments/check/{orderId}")
    @Operation(summary = "Verify payment status via Midtrans Status API and activate tier if paid")
    public ResponseEntity<?> checkAndActivate(@PathVariable String orderId) {
        User currentUser = currentUserService.getCurrentUser();
        PaymentTransaction tx = paymentTransactionRepository.findByOrderId(orderId)
                .orElseThrow(() -> new RuntimeException("Transaksi tidak ditemukan"));

        if (!tx.getUserId().equals(currentUser.getId())) {
            return ResponseEntity.status(403).body(Map.of("message", "Akses ditolak untuk transaksi ini."));
        }
        if (tx.getAmount() == null || tx.getAmount() <= 0) {
            return ResponseEntity.badRequest().body(Map.of("message", "Nominal transaksi tidak valid."));
        }

        if ("PAID".equalsIgnoreCase(tx.getStatus())) {
            return ResponseEntity.ok(Map.of(
                    "status", "PAID",
                    "tierName", tx.getTargetTierName(),
                    "message", "Pembayaran sudah terkonfirmasi dan tier aktif."
            ));
        }

        String txStatus = syncPendingTransaction(tx);

        if ("PAID".equalsIgnoreCase(tx.getStatus())) {
            return ResponseEntity.ok(Map.of(
                    "status", "PAID",
                    "tierName", tx.getTargetTierName(),
                    "message", "Pembayaran berhasil! Paket Anda sekarang aktif: " + tx.getTargetTierName()
            ));
        }

        return ResponseEntity.ok(Map.of(
                "status", tx.getStatus(),
                "midtransStatus", txStatus,
                "message", "EXPIRED".equalsIgnoreCase(tx.getStatus())
                        ? "Transaksi sudah kedaluwarsa (EXPIRED). Silakan buat transaksi upgrade baru."
                        : "Status pembayaran saat ini: " + (txStatus.isEmpty() ? tx.getStatus() : txStatus)
        ));
    }

    private String syncPendingTransaction(PaymentTransaction tx) {
        if (!"PENDING".equalsIgnoreCase(tx.getStatus())) {
            return tx.getStatus();
        }
        try {
            Map<String, Object> statusResp = midtransService.getTransactionStatus(tx.getOrderId());
            String txStatus = str(statusResp.get("transaction_status"));
            String fraudStatus = str(statusResp.get("fraud_status"));

            boolean isPaid = "settlement".equalsIgnoreCase(txStatus)
                    || ("capture".equalsIgnoreCase(txStatus)
                    && (fraudStatus.isEmpty() || "accept".equalsIgnoreCase(fraudStatus)));

            if (isPaid) {
                activateTierForTransaction(tx);
            } else if ("expire".equalsIgnoreCase(txStatus)) {
                tx.setStatus("EXPIRED");
                paymentTransactionRepository.save(tx);
            } else if ("cancel".equalsIgnoreCase(txStatus) || "deny".equalsIgnoreCase(txStatus)) {
                tx.setStatus("FAILED");
                paymentTransactionRepository.save(tx);
            }
            return txStatus;
        } catch (Exception e) {
            // Snap transaction never opened/expired after 24h
            if (tx.getCreatedAt() != null && tx.getCreatedAt().isBefore(LocalDateTime.now().minusHours(24))) {
                tx.setStatus("EXPIRED");
                paymentTransactionRepository.save(tx);
            }
            return "";
        }
    }

    @PostMapping("/api/v1/webhook/midtrans")
    @Operation(summary = "Midtrans Webhook Notification Handler")
    public ResponseEntity<?> handleMidtransWebhook(@RequestBody Map<String, Object> payload) {
        String orderId = str(payload.get("order_id"));
        String statusCode = str(payload.get("status_code"));
        String grossAmount = str(payload.get("gross_amount"));
        String signatureKey = str(payload.get("signature_key"));
        String txStatus = str(payload.get("transaction_status"));
        String fraudStatus = str(payload.get("fraud_status"));

        if (!midtransService.verifyWebhookSignature(orderId, statusCode, grossAmount, signatureKey)) {
            return ResponseEntity.status(403).body(Map.of("message", "Invalid signature"));
        }

        PaymentTransaction tx = paymentTransactionRepository.findByOrderId(orderId).orElse(null);
        if (tx == null) {
            return ResponseEntity.ok(Map.of("message", "Order not found, ignored"));
        }

        boolean isPaid = "settlement".equalsIgnoreCase(txStatus)
                || ("capture".equalsIgnoreCase(txStatus)
                && (fraudStatus.isEmpty() || "accept".equalsIgnoreCase(fraudStatus)));

        if (isPaid) {
            activateTierForTransaction(tx);
        } else if ("expire".equalsIgnoreCase(txStatus)) {
            tx.setStatus("EXPIRED");
            paymentTransactionRepository.save(tx);
        } else if ("cancel".equalsIgnoreCase(txStatus) || "deny".equalsIgnoreCase(txStatus)) {
            tx.setStatus("FAILED");
            paymentTransactionRepository.save(tx);
        }

        return ResponseEntity.ok(Map.of("status", "ok"));
    }

    private void activateTierForTransaction(PaymentTransaction tx) {
        if (!"PAID".equalsIgnoreCase(tx.getStatus())) {
            tx.setStatus("PAID");
            tx.setPaidAt(LocalDateTime.now());
            paymentTransactionRepository.save(tx);
        }

        User user = userRepository.findById(tx.getUserId()).orElse(null);
        Tier targetTier = tierRepository.findById(tx.getTargetTierId()).orElse(null);
        if (user != null && targetTier != null) {
            user.setTier(targetTier);
            userRepository.save(user);
        }
    }

    private String str(Object obj) {
        return obj != null ? obj.toString() : "";
    }
}
