package com.aicontentfactory.infrastructure.content.rewrite;

import com.aicontentfactory.domain.content.service.TextGenerationProvider;
import com.aicontentfactory.infrastructure.config.AiProviderProperties;
import com.aicontentfactory.infrastructure.config.PromptTemplateService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
@ConditionalOnProperty(name = "ai.text-generation.default-provider", havingValue = "agnes", matchIfMissing = false)
public class AgnesTextGenerationProvider implements TextGenerationProvider {

    private final AiProviderProperties.ProviderConfig config;
    private final RestTemplate restTemplate;
    private final PromptTemplateService promptTemplateService;

    public AgnesTextGenerationProvider(AiProviderProperties properties, PromptTemplateService promptTemplateService) {
        this.config = properties.getTextGeneration().getActive();
        this.restTemplate = new RestTemplate();
        this.promptTemplateService = promptTemplateService;
        log.info("Agnes TextGeneration activated: model={}, endpoint={}",
                config != null ? config.getModelId() : "missing",
                config != null ? config.getEndpoint() : "missing");
    }

    @Override
    @SuppressWarnings("unchecked")
    public String rewrite(String rawText, String language, String platform) {
        String platformKey = normalizePlatform(platform);
        String platformPrompt = promptTemplateService.render("content.rewrite.platform." + platformKey);
        String systemPrompt = promptTemplateService.render("content.rewrite.system");
        String userPrompt = promptTemplateService.render("content.rewrite.user", platformPrompt, rawText);
        String content = chat(systemPrompt, userPrompt, 0.7);
        log.info("Agnes rewrite finished: platform={}, inputLen={}, outputLen={}",
                platformKey, rawText.length(), content.length());
        return content;
    }

    @Override
    public String translate(String text, String sourceLanguage, String targetLanguage) {
        String systemPrompt = promptTemplateService.render("content.translate.system");
        String userPrompt = promptTemplateService.render("content.translate.user",
                sourceLanguage,
                targetLanguage,
                text);
        String content = chat(systemPrompt, userPrompt, 0.2);
        log.info("Agnes translation finished: source={}, target={}, inputLen={}, outputLen={}",
                sourceLanguage, targetLanguage, text != null ? text.length() : 0, content.length());
        return content;
    }

    @SuppressWarnings("unchecked")
    private String chat(String systemPrompt, String userPrompt, double temperature) {
        validateConfig();
        Map<String, Object> body = Map.of(
                "model", config.getModelId(),
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                ),
                "temperature", temperature
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(config.getApiKey());

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);
        String url = normalizeEndpoint(config.getEndpoint());

        try {
            ResponseEntity<Map> response = restTemplate.postForEntity(url, request, Map.class);
            Map<String, Object> respBody = response.getBody();
            if (respBody == null) {
                throw new RuntimeException("Agnes API returned empty response");
            }
            List<Map<String, Object>> choices = (List<Map<String, Object>>) respBody.get("choices");
            Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
            String content = (String) message.get("content");
            if (content == null || content.isBlank()) {
                throw new RuntimeException("Agnes API returned empty content");
            }
            return content;
        } catch (Exception e) {
            log.error("Agnes API failed: {}", e.getMessage(), e);
            throw new RuntimeException("Agnes AI service temporarily unavailable, please retry later", e);
        }
    }

    private String normalizePlatform(String platform) {
        if (platform == null || platform.isBlank()) {
            throw new IllegalArgumentException("请选择文案优化平台专家");
        }
        return switch (platform.trim().toUpperCase()) {
            case "DOUYIN" -> "douyin";
            case "KUAISHOU" -> "kuaishou";
            case "WECHAT", "WECHAT_OFFICIAL" -> "wechat";
            case "XIAOHONGSHU" -> "xiaohongshu";
            default -> throw new IllegalArgumentException("不支持的平台专家: " + platform);
        };
    }

    private String normalizeEndpoint(String endpoint) {
        if (endpoint == null || endpoint.isBlank()) {
            return "https://apihub.agnes-ai.com/v1/chat/completions";
        }
        return endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private void validateConfig() {
        if (config == null || isBlank(config.getModelId()) || isBlank(config.getApiKey()) || isBlank(config.getEndpoint())) {
            throw new IllegalStateException("Agnes text generation provider config is missing");
        }
    }
}
