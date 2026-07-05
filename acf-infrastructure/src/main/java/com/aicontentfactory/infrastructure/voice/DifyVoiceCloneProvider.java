package com.aicontentfactory.infrastructure.voice;

import com.aicontentfactory.domain.voice.service.VoiceCloneProvider;
import com.aicontentfactory.infrastructure.config.AiProviderProperties;
import com.aicontentfactory.infrastructure.config.LocalStorageProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dify audio_clone workflow adapter.
 *
 * The workflow expects a real file input: upload local audio to Dify first,
 * then pass the returned upload_file_id into the workflow file variable.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "ai.voice-clone.default-provider", havingValue = "dify", matchIfMissing = false)
public class DifyVoiceCloneProvider implements VoiceCloneProvider {

    private static final String WORKFLOW_RUN_PATH = "/workflows/run";
    private static final String FILE_UPLOAD_PATH = "/files/upload";
    private static final String DIFY_USER = "acf-audio-clone";

    private final RestTemplate restTemplate;
    private final AiProviderProperties.ProviderConfig config;
    private final LocalStorageProperties storageProperties;

    public DifyVoiceCloneProvider(AiProviderProperties properties, LocalStorageProperties storageProperties) {
        this.restTemplate = new RestTemplate();
        this.config = properties.getVoiceClone().getActive();
        this.storageProperties = storageProperties;
        AiProviderProperties.ProviderConfig videoConfig = properties.getVideoParse().getActive();
        boolean sameAsVideoParseKey = videoConfig != null
                && config != null
                && config.getApiKey() != null
                && config.getApiKey().equals(videoConfig.getApiKey());
        log.info("Dify VoiceClone activated: workflow={}, endpoint={}, sameKeyAsVideoParse={}",
                config != null ? config.getModelId() : "missing",
                config != null ? config.getEndpoint() : "missing",
                sameAsVideoParseKey);
        if (sameAsVideoParseKey) {
            log.warn("Dify audio_clone is using the same API key as video-to-text. "
                    + "Dify workflow APIs are app-key scoped; configure DIFY_AUDIO_CLONE_API_KEY "
                    + "with the audio_clone app key if voice generation returns video workflow parameters.");
        }
    }

    @Override
    public String synthesize(String sourceAudioUrl, String text, String emotion, double speed, String language) {
        validateConfig();
        Map<String, Object> fileInput = buildFileInput(sourceAudioUrl);

        Map<String, Object> inputs = new LinkedHashMap<>();
        inputs.put("audio_file", fileInput);
        inputs.put("audio_text", text);
        // Keep the legacy Dify Array[File] input populated for workflows that still reference it.
        inputs.put("userinput.files", List.of(fileInput));

        Map<String, Object> outputs = runWorkflow(inputs);
        String audioUrl = firstString(outputs,
                "audio_url",
                "audioUrl",
                "file_url",
                "fileUrl",
                "url",
                "result",
                "output");
        if (audioUrl == null || audioUrl.isBlank()) {
            throw new RuntimeException("Dify audio_clone workflow returned empty audio_url");
        }
        log.info("Dify audio_clone finished: sourceAudio={}, textLen={}, output={}",
                sourceAudioUrl, text != null ? text.length() : 0, audioUrl);
        return audioUrl;
    }

    private Map<String, Object> buildFileInput(String sourceAudioUrl) {
        if (sourceAudioUrl == null || sourceAudioUrl.isBlank()) {
            throw new IllegalArgumentException("Source audio URL is empty");
        }
        String trimmed = sourceAudioUrl.trim();
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return Map.of(
                    "type", "audio",
                    "transfer_method", "remote_url",
                    "url", trimmed
            );
        }

        String uploadFileId = uploadLocalFile(resolveLocalFile(trimmed));
        return Map.of(
                "type", "audio",
                "transfer_method", "local_file",
                "upload_file_id", uploadFileId
        );
    }

    @SuppressWarnings("unchecked")
    private String uploadLocalFile(Path filePath) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);
            headers.setBearerAuth(config.getApiKey());

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", new FileSystemResource(filePath));
            body.add("user", DIFY_USER);

            ResponseEntity<Map> response = restTemplate.postForEntity(
                    normalizeEndpoint(config.getEndpoint()) + FILE_UPLOAD_PATH,
                    new HttpEntity<>(body, headers),
                    Map.class
            );
            Map<String, Object> responseBody = response.getBody();
            if (responseBody == null || responseBody.get("id") == null) {
                throw new RuntimeException("Dify upload returned empty file id");
            }
            String uploadFileId = String.valueOf(responseBody.get("id"));
            log.info("Dify file uploaded: path={}, uploadFileId={}", filePath, uploadFileId);
            return uploadFileId;
        } catch (Exception e) {
            log.error("Dify file upload failed: path={}, error={}", filePath, e.getMessage(), e);
            throw new RuntimeException("Dify file upload failed: " + e.getMessage(), e);
        }
    }

    private Path resolveLocalFile(String materialUrl) {
        String urlPrefix = storageProperties.getUrlPrefix();
        String relativePath = materialUrl;
        if (urlPrefix != null && !urlPrefix.isBlank() && relativePath.startsWith(urlPrefix)) {
            relativePath = relativePath.substring(urlPrefix.length());
        }
        while (relativePath.startsWith("/") || relativePath.startsWith("\\")) {
            relativePath = relativePath.substring(1);
        }

        Path basePath = Paths.get(storageProperties.getBasePath()).toAbsolutePath().normalize();
        Path filePath = basePath.resolve(relativePath).normalize();
        if (!filePath.startsWith(basePath)) {
            throw new IllegalArgumentException("Invalid material path: " + materialUrl);
        }
        if (!Files.isRegularFile(filePath)) {
            throw new IllegalArgumentException("Audio material file not found: " + filePath);
        }
        return filePath;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> runWorkflow(Map<String, Object> inputs) {
        try {
            Map<String, Object> body = Map.of(
                    "inputs", inputs,
                    "response_mode", "blocking",
                    "user", DIFY_USER
            );

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(config.getApiKey());

            ResponseEntity<Map> response = restTemplate.postForEntity(
                    normalizeEndpoint(config.getEndpoint()) + WORKFLOW_RUN_PATH,
                    new HttpEntity<>(body, headers),
                    Map.class
            );

            return extractOutputs(response.getBody());
        } catch (RestClientResponseException e) {
            String responseBody = e.getResponseBodyAsString();
            String diagnostic = diagnoseWorkflowError(responseBody);
            log.error("Dify audio_clone workflow failed: status={}, error={}, diagnostic={}",
                    e.getStatusCode(), responseBody, diagnostic, e);
            throw new RuntimeException("Dify audio_clone workflow failed: " + diagnostic, e);
        } catch (Exception e) {
            log.error("Dify audio_clone workflow failed: error={}", e.getMessage(), e);
            throw new RuntimeException("Dify audio_clone workflow failed: " + e.getMessage(), e);
        }
    }

    private String diagnoseWorkflowError(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return "empty error response";
        }
        if (responseBody.contains("fenxliang_url")) {
            return "Dify returned fenxliang_url validation error. The API key is likely bound to the video-to-text app, not the audio_clone workflow app. Configure DIFY_AUDIO_CLONE_API_KEY with the audio_clone app key.";
        }
        return responseBody;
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

    private String firstString(Map<String, Object> outputs, String... keys) {
        for (String key : keys) {
            Object value = outputs.get(key);
            if (value != null && !String.valueOf(value).isBlank()) {
                return String.valueOf(value);
            }
        }
        for (Object value : outputs.values()) {
            if (value instanceof String s && !s.isBlank()) {
                return s;
            }
        }
        return null;
    }

    private String normalizeEndpoint(String endpoint) {
        if (endpoint == null || endpoint.isBlank()) {
            return "https://api.dify.ai/v1";
        }
        return endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private void validateConfig() {
        if (config == null || isBlank(config.getModelId()) || isBlank(config.getApiKey()) || isBlank(config.getEndpoint())) {
            throw new IllegalStateException("Dify voice clone provider config is missing");
        }
    }
}
