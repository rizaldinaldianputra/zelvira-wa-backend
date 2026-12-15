package com.zelvira.wagateway.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zelvira.wagateway.entity.AiChatHistory;
import com.zelvira.wagateway.entity.Device;
import com.zelvira.wagateway.entity.DeviceAiSetting;
import com.zelvira.wagateway.repository.AiChatHistoryRepository;
import com.zelvira.wagateway.repository.DeviceAiSettingRepository;
import com.zelvira.wagateway.repository.DeviceRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class AiService {

    @Value("${litellm.api.url:http://localhost:4000}")
    private String liteLlmUrl;

    @Value("${litellm.api.key:sk-zelvira-master-key}")
    private String liteLlmKey;

    @Autowired
    private DeviceAiSettingRepository deviceAiSettingRepository;

    @Autowired
    private AiChatHistoryRepository aiChatHistoryRepository;

    @Autowired
    private DeviceRepository deviceRepository;

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Get list of models available in the router with human-friendly metadata
     */
    public List<Map<String, Object>> getAvailableModels() {
        List<Map<String, Object>> models = new ArrayList<>();

        models.add(Map.of(
                "id", "gemini-1.5-flash",
                "name", "Gemini 1.5 Flash",
                "provider", "Google",
                "category", "fast",
                "badge", "⚡ Super Cepat & Hemat",
                "description", "Respon kilat (~1s), sangat murah, cocok untuk CS toko & auto-reply volume tinggi.",
                "contextWindow", "1M tokens",
                "isDefault", true));

        models.add(Map.of(
                "id", "gpt-4o-mini",
                "name", "GPT-4o Mini",
                "provider", "OpenAI",
                "category", "balanced",
                "badge", "🧠 Pintar & Populer",
                "description", "Model OpenAI paling efisien dengan pemahaman bahasa Indonesia yang sangat luwes.",
                "contextWindow", "128K tokens",
                "isDefault", false));

        models.add(Map.of(
                "id", "deepseek-chat",
                "name", "DeepSeek V3",
                "provider", "DeepSeek",
                "category", "value",
                "badge", "🚀 Hemat & Berkualitas",
                "description", "Kemampuan setara model flagship dengan biaya token sangat terjangkau.",
                "contextWindow", "64K tokens",
                "isDefault", false));

        models.add(Map.of(
                "id", "llama-3.3-70b",
                "name", "Llama 3.3 70B (Groq)",
                "provider", "Meta / Groq",
                "category", "fast",
                "badge", "⚡ Kecepatan Tertinggi",
                "description", "Ditenagai chip LPU Groq dengan latency terendah di kelasnya.",
                "contextWindow", "128K tokens",
                "isDefault", false));

        models.add(Map.of(
                "id", "gemini-1.5-pro",
                "name", "Gemini 1.5 Pro",
                "provider", "Google",
                "category", "advanced",
                "badge", "🎯 Akurasi Tinggi",
                "description", "Mampu menganalisis konteks dokumen panjang dan instruksi SOP kompleks.",
                "contextWindow", "2M tokens",
                "isDefault", false));

        models.add(Map.of(
                "id", "claude-3-5-sonnet",
                "name", "Claude 3.5 Sonnet",
                "provider", "Anthropic",
                "category", "flagship",
                "badge", "👑 Paling Natural & Pintar",
                "description", "Gaya bahasa paling ramah, empatik, dan persuasif untuk sales & closing.",
                "contextWindow", "200K tokens",
                "isDefault", false));

        models.add(Map.of(
                "id", "nvidia/nemotron-70b-instruct",
                "name", "NVIDIA Nemotron 70B",
                "provider", "NVIDIA Build (NIM)",
                "category", "advanced",
                "badge", "🟢 NVIDIA Build / NIM",
                "description", "Model penalaran canggih dari platform build.nvidia.com dengan integrasi NVIDIA NIM.",
                "contextWindow", "128K tokens",
                "isDefault", false));

        models.add(Map.of(
                "id", "nvidia/llama-3.1-8b-instruct",
                "name", "Llama 3.1 8B (NVIDIA)",
                "provider", "NVIDIA Build (NIM)",
                "category", "fast",
                "badge", "⚡ NVIDIA Fast",
                "description", "Inferensi super cepat ditenagai akselerasi GPU NVIDIA Cloud (build.nvidia.com).",
                "contextWindow", "128K tokens",
                "isDefault", false));

        return models;
    }

    /**
     * Get or create AI setting for a device
     */
    public DeviceAiSetting getOrCreateSetting(Long deviceId) {
        return deviceAiSettingRepository.findByDeviceId(deviceId)
                .orElseGet(() -> {
                    Device device = deviceRepository.findById(deviceId)
                            .orElseThrow(() -> new RuntimeException("Device not found with id: " + deviceId));
                    DeviceAiSetting setting = new DeviceAiSetting();
                    setting.setDevice(device);
                    return deviceAiSettingRepository.save(setting);
                });
    }

    /**
     * Update AI setting for a device
     */
    public DeviceAiSetting updateSetting(Long deviceId, DeviceAiSetting request) {
        DeviceAiSetting setting = getOrCreateSetting(deviceId);
        if (request.getIsEnabled() != null)
            setting.setIsEnabled(request.getIsEnabled());
        if (request.getSelectedModel() != null)
            setting.setSelectedModel(request.getSelectedModel());
        if (request.getSystemPrompt() != null)
            setting.setSystemPrompt(request.getSystemPrompt());
        if (request.getTemperature() != null)
            setting.setTemperature(request.getTemperature());
        if (request.getMaxHistoryTurns() != null)
            setting.setMaxHistoryTurns(request.getMaxHistoryTurns());
        if (request.getTriggerMode() != null)
            setting.setTriggerMode(request.getTriggerMode());

        // BYOR (Bring Your Own Router / Key) settings
        if (request.getGeminiApiKey() != null)
            setting.setGeminiApiKey(request.getGeminiApiKey());
        if (request.getOpenaiApiKey() != null)
            setting.setOpenaiApiKey(request.getOpenaiApiKey());
        if (request.getDeepseekApiKey() != null)
            setting.setDeepseekApiKey(request.getDeepseekApiKey());
        if (request.getGroqApiKey() != null)
            setting.setGroqApiKey(request.getGroqApiKey());
        if (request.getAnthropicApiKey() != null)
            setting.setAnthropicApiKey(request.getAnthropicApiKey());
        if (request.getNvidiaApiKey() != null)
            setting.setNvidiaApiKey(request.getNvidiaApiKey());
        if (request.getCustomBaseUrl() != null)
            setting.setCustomBaseUrl(request.getCustomBaseUrl());
        if (request.getCustomApiKey() != null)
            setting.setCustomApiKey(request.getCustomApiKey());
        if (request.getCustomModelName() != null)
            setting.setCustomModelName(request.getCustomModelName());
        if (request.getUseCustomRouter() != null)
            setting.setUseCustomRouter(request.getUseCustomRouter());

        setting.setUpdatedAt(LocalDateTime.now());
        return deviceAiSettingRepository.save(setting);
    }

    /**
     * Generate response for an incoming WhatsApp message with conversation memory
     */
    @Transactional
    public String generateResponseForMessage(String sessionId, String senderNumber, String incomingText) {
        Optional<DeviceAiSetting> settingOpt = deviceAiSettingRepository.findByDevice_SessionId(sessionId);
        if (settingOpt.isEmpty() || !Boolean.TRUE.equals(settingOpt.get().getIsEnabled())) {
            return null; // AI disabled for this device
        }

        DeviceAiSetting setting = settingOpt.get();

        // 1. Fetch recent conversation history
        int historyLimit = setting.getMaxHistoryTurns() != null ? setting.getMaxHistoryTurns() : 6;
        List<AiChatHistory> recentHistory = aiChatHistoryRepository
                .findTop10BySessionIdAndSenderNumberOrderByCreatedAtDesc(sessionId, senderNumber);

        // Reverse so oldest message is first
        Collections.reverse(recentHistory);

        // 2. Build OpenAI-compatible messages array
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", setting.getSystemPrompt()));

        int count = 0;
        int startIdx = Math.max(0, recentHistory.size() - historyLimit);
        for (int i = startIdx; i < recentHistory.size(); i++) {
            AiChatHistory h = recentHistory.get(i);
            messages.add(Map.of("role", h.getRole(), "content", h.getContent()));
        }

        // Add current user message
        messages.add(Map.of("role", "user", "content", incomingText));

        // 3. Save incoming message to history
        AiChatHistory userMsg = new AiChatHistory();
        userMsg.setSessionId(sessionId);
        userMsg.setSenderNumber(senderNumber);
        userMsg.setRole("user");
        userMsg.setContent(incomingText);
        aiChatHistoryRepository.save(userMsg);

        // 4. Resolve BYOR / Dynamic key for selected model
        String targetModel = setting.getSelectedModel();
        String dynamicApiKey = null;
        String dynamicApiBase = null;

        if (Boolean.TRUE.equals(setting.getUseCustomRouter())) {
            dynamicApiKey = setting.getCustomApiKey();
            dynamicApiBase = setting.getCustomBaseUrl();
            if (setting.getCustomModelName() != null && !setting.getCustomModelName().isBlank()) {
                targetModel = setting.getCustomModelName();
            }
        } else {
            if (targetModel.startsWith("nvidia/")) {
                dynamicApiKey = setting.getNvidiaApiKey();
                dynamicApiBase = "https://integrate.api.nvidia.com/v1";
            } else if (targetModel.contains("gemini")) {
                dynamicApiKey = setting.getGeminiApiKey();
            } else if (targetModel.contains("gpt")) {
                dynamicApiKey = setting.getOpenaiApiKey();
            } else if (targetModel.contains("deepseek")) {
                dynamicApiKey = setting.getDeepseekApiKey();
            } else if (targetModel.contains("llama")) {
                dynamicApiKey = setting.getGroqApiKey();
            } else if (targetModel.contains("claude")) {
                dynamicApiKey = setting.getAnthropicApiKey();
            }
        }

        // 5. Call LiteLLM router
        String replyText = callLiteLlm(targetModel, messages, setting.getTemperature(), dynamicApiKey, dynamicApiBase);

        if (replyText != null && !replyText.trim().isEmpty()) {
            // 6. Save assistant response to history
            AiChatHistory botMsg = new AiChatHistory();
            botMsg.setSessionId(sessionId);
            botMsg.setSenderNumber(senderNumber);
            botMsg.setRole("assistant");
            botMsg.setContent(replyText.trim());
            aiChatHistoryRepository.save(botMsg);
        }

        return replyText;
    }

    /**
     * Test prompt simulation (Playground in Admin Dashboard)
     */
    public String testChat(String model, String systemPrompt, String message, Double temperature, String apiKey,
            String apiBase) {
        List<Map<String, String>> messages = new ArrayList<>();
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            messages.add(Map.of("role", "system", "content", systemPrompt));
        }
        messages.add(Map.of("role", "user", "content", message));

        String resolvedApiBase = apiBase;
        if (model != null && model.startsWith("nvidia/") && (resolvedApiBase == null || resolvedApiBase.isBlank())) {
            resolvedApiBase = "https://integrate.api.nvidia.com/v1";
        }

        return callLiteLlm(model, messages, temperature != null ? temperature : 0.7, apiKey, resolvedApiBase);
    }

    /**
     * Clear chat memory for a specific sender
     */
    @Transactional
    public void clearHistory(String sessionId, String senderNumber) {
        aiChatHistoryRepository.deleteBySessionIdAndSenderNumber(sessionId, senderNumber);
    }

    /**
     * Core LiteLLM API call adhering to standard OpenAI /v1/chat/completions
     * specification
     */
    private String callLiteLlm(String model, List<Map<String, String>> messages, Double temperature,
            String dynamicApiKey, String dynamicApiBase) {
        String url = liteLlmUrl + "/v1/chat/completions";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (liteLlmKey != null && !liteLlmKey.isEmpty()) {
            headers.setBearerAuth(liteLlmKey);
        }

        Map<String, Object> body = new HashMap<>();
        body.put("model", model != null ? model : "gemini-1.5-flash");
        body.put("messages", messages);
        body.put("temperature", temperature != null ? temperature : 0.7);

        // BYOR: Inject user's custom API key & Base URL if provided
        if (dynamicApiKey != null && !dynamicApiKey.isBlank()) {
            body.put("api_key", dynamicApiKey.trim());
        }
        if (dynamicApiBase != null && !dynamicApiBase.isBlank()) {
            body.put("api_base", dynamicApiBase.trim());
        }

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

        try {
            String responseStr = restTemplate.postForObject(url, request, String.class);
            if (responseStr != null) {
                JsonNode root = objectMapper.readTree(responseStr);
                JsonNode choices = root.path("choices");
                if (choices.isArray() && choices.size() > 0) {
                    JsonNode messageNode = choices.get(0).path("message");
                    return messageNode.path("content").asText();
                }
            }
        } catch (org.springframework.web.client.HttpStatusCodeException e) {
            String respBody = e.getResponseBodyAsString();
            System.err.println("LiteLLM router error (" + e.getStatusCode() + "): " + respBody);
            if (respBody.contains("API_KEY_INVALID") || respBody.contains("API key not valid")
                    || respBody.contains("AuthenticationError")) {
                return "❌ API Key tidak valid. Silakan periksa kembali API Key untuk provider ini di panel BYOR.";
            }
            if (respBody.contains("Missing") && respBody.contains("API key")) {
                return "⚠️ API Key belum diisi untuk provider ini. Silakan masukkan API Key Anda di panel BYOR.";
            }
            return "Maaf, terjadi kendala pada provider AI: " + e.getStatusCode() + " - " + respBody;
        } catch (Exception e) {
            System.err.println("Failed to call LiteLLM router: " + e.getMessage());
            return "Maaf, saat ini asisten AI sedang tidak dapat merespon. Error: " + e.getMessage();
        }

        return null;
    }
}
