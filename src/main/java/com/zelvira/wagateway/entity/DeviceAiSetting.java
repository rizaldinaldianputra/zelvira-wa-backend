package com.zelvira.wagateway.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "device_ai_settings")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DeviceAiSetting {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "device_id", nullable = false, unique = true)
    private Device device;

    @Column(name = "is_enabled", nullable = false)
    private Boolean isEnabled = false;

    @Column(name = "selected_model", nullable = false)
    private String selectedModel = "gemini-1.5-flash";

    @Column(name = "system_prompt", columnDefinition = "TEXT")
    private String systemPrompt = "Kamu adalah customer service profesional dan ramah dari Zelvira. Jawab pertanyaan pelanggan dengan singkat, jelas, dan santun. Jangan mengarang informasi di luar konteks.";

    @Column(name = "temperature")
    private Double temperature = 0.7;

    @Column(name = "max_history_turns")
    private Integer maxHistoryTurns = 6;

    @Column(name = "trigger_mode")
    private String triggerMode = "UNKNOWN_ONLY"; // "ALL" or "UNKNOWN_ONLY" (fallback when no keyword matches)

    @Column(name = "gemini_api_key", length = 500)
    private String geminiApiKey;

    @Column(name = "openai_api_key", length = 500)
    private String openaiApiKey;

    @Column(name = "deepseek_api_key", length = 500)
    private String deepseekApiKey;

    @Column(name = "groq_api_key", length = 500)
    private String groqApiKey;

    @Column(name = "anthropic_api_key", length = 500)
    private String anthropicApiKey;

    @Column(name = "nvidia_api_key", length = 500)
    private String nvidiaApiKey;

    @Column(name = "custom_base_url", length = 500)
    private String customBaseUrl;

    @Column(name = "custom_api_key", length = 500)
    private String customApiKey;

    @Column(name = "custom_model_name", length = 100)
    private String customModelName;

    @Column(name = "use_custom_router")
    private Boolean useCustomRouter = false;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();
}
