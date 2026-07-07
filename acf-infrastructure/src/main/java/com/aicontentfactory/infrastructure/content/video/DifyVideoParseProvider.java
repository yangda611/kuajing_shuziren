package com.aicontentfactory.infrastructure.content.video;

import com.aicontentfactory.domain.content.service.VideoParseProvider;
import com.aicontentfactory.infrastructure.config.AiProviderProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Dify Workflow 视频文案提取 Provider。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "ai.video-parse.default-provider", havingValue = "dify", matchIfMissing = false)
public class DifyVideoParseProvider implements VideoParseProvider {

    private static final String WORKFLOW_RUN_PATH = "/workflows/run";

    private final RestTemplate restTemplate;
    private final AiProviderProperties.ProviderConfig config;

    public DifyVideoParseProvider(AiProviderProperties properties) {
        this.restTemplate = new RestTemplate();
        this.config = properties.getVideoParse().getActive();
        log.info("Dify VideoParse 已激活: workflow={}, endpoint={}",
                config != null ? config.getModelId() : "missing",
                config != null ? config.getEndpoint() : "missing");
    }

    @Override
    @SuppressWarnings("unchecked")
    public VideoParseResult parse(String shareText) {
        validateConfig();
        try {
            Map<String, Object> body = Map.of(
                    "inputs", Map.of("fenxliang_url", shareText),
                    "response_mode", "blocking",
                    "user", "acf-video-to-text"
            );

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(config.getApiKey());

            ResponseEntity<Map> response = restTemplate.postForEntity(
                    normalizeEndpoint(config.getEndpoint()) + WORKFLOW_RUN_PATH,
                    new HttpEntity<>(body, headers),
                    Map.class
            );

            Map<String, Object> responseBody = response.getBody();
            Map<String, Object> outputs = extractOutputs(responseBody);
            String videoText = stringValue(outputs.get("video_text"));
            String title = stringValue(outputs.get("vide_title"));
            String author = stringValue(outputs.get("author"));

            if (videoText == null || videoText.isBlank()) {
                throw new RuntimeException("Dify workflow returned empty video_text");
            }

            log.info("Dify 视频解析完成: textLen={}, title={}, author={}",
                    videoText.length(), title, author);
            return new VideoParseResult(videoText, "zh", title, author);
        } catch (Exception e) {
            log.error("Dify 视频解析失败: error={}", e.getMessage(), e);
            throw new RuntimeException("Dify 视频解析失败: " + e.getMessage(), e);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> extractOutputs(Map<String, Object> responseBody) {
        if (responseBody == null) {
            throw new RuntimeException("Dify workflow returned empty response");
        }
        Object data = responseBody.get("data");
        if (data instanceof Map<?, ?> dataMap) {
            Object outputs = ((Map<String, Object>) dataMap).get("outputs");
            if (outputs instanceof Map<?, ?> outputMap) {
                return (Map<String, Object>) outputMap;
            }
            Object status = ((Map<String, Object>) dataMap).get("status");
            Object error = ((Map<String, Object>) dataMap).get("error");
            throw new RuntimeException("Dify workflow status=" + status + ", error=" + error);
        }
        Object outputs = responseBody.get("outputs");
        if (outputs instanceof Map<?, ?> outputMap) {
            return (Map<String, Object>) outputMap;
        }
        throw new RuntimeException("Dify workflow response missing outputs");
    }

    private String normalizeEndpoint(String endpoint) {
        if (endpoint == null || endpoint.isBlank()) {
            return "https://api.dify.ai/v1";
        }
        return endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
    }

    private String stringValue(Object value) {
        return value != null ? String.valueOf(value) : null;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private void validateConfig() {
        if (config == null || isBlank(config.getModelId()) || isBlank(config.getApiKey()) || isBlank(config.getEndpoint())) {
            throw new IllegalStateException("视频文案提取的 Dify 配置缺失，请在环境变量中配置 DIFY_VIDEO_PARSE_API_KEY 或 DIFY_API_KEY，并确认 DIFY_WORKFLOW_NAME 指向视频解析工作流");
        }
    }
}
