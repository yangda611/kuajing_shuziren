package com.aicontentfactory.infrastructure.content.legal;

import com.aicontentfactory.domain.content.service.LegalReviewProvider;
import com.aicontentfactory.infrastructure.config.AiProviderProperties;
import com.aicontentfactory.infrastructure.config.PromptTemplateService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Component
@Profile("!test")
public class LlmLegalReviewProvider implements LegalReviewProvider {

    private final AiProviderProperties.ProviderConfig config;
    private final RestTemplate restTemplate;
    private final PromptTemplateService promptTemplateService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public LlmLegalReviewProvider(AiProviderProperties properties, PromptTemplateService promptTemplateService) {
        this.config = properties.getLegalReview().getActive();
        this.restTemplate = new RestTemplate();
        this.promptTemplateService = promptTemplateService;
        log.info("LlmLegalReviewProvider activated: model={}, endpoint={}",
                config != null ? config.getModelId() : "null",
                config != null ? config.getEndpoint() : "null");
    }

    @Override
    public LegalReviewResult review(String text) {
        validateConfig();
        Map<String, Object> body = Map.of(
                "model", config.getModelId(),
                "messages", List.of(
                        Map.of("role", "system", "content", promptTemplateService.render("legal.review.system")),
                        Map.of("role", "user", "content", promptTemplateService.render("legal.review.user", text))
                ),
                "temperature", 0.1
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(config.getApiKey());

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);
        String url = normalizeEndpoint(config.getEndpoint());

        try {
            log.info("Submitting legal review: textLen={}, model={}", text.length(), config.getModelId());
            ResponseEntity<Map> response = restTemplate.postForEntity(url, request, Map.class);
            Map<String, Object> respBody = response.getBody();
            List<Map<String, Object>> choices = (List<Map<String, Object>>) respBody.get("choices");
            String content = (String) ((Map<String, Object>) choices.get(0).get("message")).get("content");

            LegalReviewResult result = parseReviewResult(content);
            log.info("Legal review completed: status={}, comment={}",
                    result.status(), result.comment() == null ? "" : result.comment().substring(0, Math.min(50, result.comment().length())));
            return result;

        } catch (Exception e) {
            log.error("Legal review LLM call failed: {}", e.getMessage(), e);
            throw new RuntimeException("法务审核服务暂时不可用，请稍后重试", e);
        }
    }

    private LegalReviewResult parseReviewResult(String content) {
        try {
            String json = content.trim();
            int start = json.indexOf('{');
            int end = json.lastIndexOf('}');
            if (start >= 0 && end > start) {
                json = json.substring(start, end + 1);
            }
            Map<String, Object> map = objectMapper.readValue(json, Map.class);
            String status = String.valueOf(map.getOrDefault("status", "PASS"));
            String comment = String.valueOf(map.getOrDefault("comment", ""));
            String issues = joinIssues(map.get("issues"));
            if (!issues.isBlank()) {
                comment = (comment == null || comment.isBlank() ? "" : comment + " ") + "不合格文字：" + issues;
            }
            if ("REJECTED".equalsIgnoreCase(status)) {
                return LegalReviewResult.rejected(comment, issues.isBlank() ? null : issues);
            }
            return LegalReviewResult.pass(comment.isEmpty() ? "法务审核通过" : comment);
        } catch (Exception e) {
            log.warn("Legal review result parse failed: content={}", content.substring(0, Math.min(100, content.length())));
            throw new RuntimeException("Legal review result parse failed", e);
        }
    }

    private String joinIssues(Object value) {
        if (!(value instanceof List<?> list)) {
            return "";
        }
        return list.stream()
                .map(String::valueOf)
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .collect(Collectors.joining("、"));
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
        if (config == null || isBlank(config.getModelId()) || isBlank(config.getApiKey())
                || isBlank(config.getEndpoint()) || "mock".equalsIgnoreCase(config.getModelId())) {
            throw new IllegalStateException("Legal review requires a real AI provider configuration");
        }
    }
}
