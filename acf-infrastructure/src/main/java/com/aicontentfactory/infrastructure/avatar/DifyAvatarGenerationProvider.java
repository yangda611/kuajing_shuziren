package com.aicontentfactory.infrastructure.avatar;

import com.aicontentfactory.domain.avatar.service.AvatarGenerationProvider;
import com.aicontentfactory.infrastructure.config.AiProviderProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

@Slf4j
@Component
@ConditionalOnProperty(name = "ai.avatar-generation.default-provider", havingValue = "dify", matchIfMissing = false)
public class DifyAvatarGenerationProvider implements AvatarGenerationProvider {

    private static final String WORKFLOW_RUN_PATH = "/workflows/run";
    private static final String DIFY_USER = "acf-avatar-video";
    private static final Pattern URL_PATTERN = Pattern.compile("https?://\\S+", Pattern.CASE_INSENSITIVE);

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final AiProviderProperties.ProviderConfig config;

    public DifyAvatarGenerationProvider(AiProviderProperties properties, ObjectMapper objectMapper) {
        this.restTemplate = restTemplate(Duration.ofMinutes(12));
        this.objectMapper = objectMapper;
        this.config = properties.getAvatarGeneration().getActive();
        log.info("Dify AvatarGeneration activated: workflow={}, endpoint={}",
                config != null ? config.getModelId() : "missing",
                config != null ? config.getEndpoint() : "missing");
    }

    @Override
    public String generateAvatar(String avatarProfileId, String audioUrl, String text) {
        return generateAvatarFromTemplate(avatarProfileId, audioUrl, null, text);
    }

    @Override
    public String generateAvatarFromTemplate(String videoUrl, String audioUrl, String refImageUrl, String text) {
        validateConfig();
        if (isBlank(videoUrl)) {
            throw new IllegalArgumentException("video_url is empty");
        }
        if (isBlank(audioUrl)) {
            throw new IllegalArgumentException("audio_url is empty");
        }

        Map<String, Object> inputs = new LinkedHashMap<>();
        inputs.put("video_url", videoUrl);
        inputs.put("audio_url", audioUrl);
        inputs.put("ref_image_url", refImageUrl == null ? "" : refImageUrl);
        inputs.put("userinput.files", List.of());

        log.info("Dify avatar workflow starting: video={}, audio={}, hasRefImage={}",
                safeUrl(videoUrl), safeUrl(audioUrl), !isBlank(refImageUrl));

        WorkflowRunResult workflow = runWorkflow(inputs);
        String result = firstString(workflow.outputs(),
                "video_url",
                "video_url_result",
                "videoUrl",
                "file_url",
                "fileUrl",
                "url",
                "result",
                "output");
        if (isBlank(result)) {
            throw new RuntimeException("Dify shuziren_video workflow did not produce video_url. "
                    + workflow.diagnostic());
        }
        log.info("Dify avatar workflow finished: status={}, workflowRunId={}, output={}",
                workflow.status(), workflow.workflowRunId(), safeUrl(result));
        return result;
    }

    @SuppressWarnings("unchecked")
    private WorkflowRunResult runWorkflow(Map<String, Object> inputs) {
        try {
            Map<String, Object> body = Map.of(
                    "inputs", inputs,
                    "response_mode", "streaming",
                    "user", DIFY_USER
            );

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(config.getApiKey());

            return restTemplate.execute(
                    normalizeEndpoint(config.getEndpoint()) + WORKFLOW_RUN_PATH,
                    org.springframework.http.HttpMethod.POST,
                    request -> {
                        request.getHeaders().putAll(headers);
                        objectMapper.writeValue(request.getBody(), body);
                    },
                    response -> {
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            String responseBody = new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8);
                            throw new RuntimeException(diagnoseWorkflowError(responseBody));
                        }
                        MediaType contentType = response.getHeaders().getContentType();
                        if (contentType != null && MediaType.APPLICATION_JSON.includes(contentType)) {
                            Map<String, Object> responseBody = objectMapper.readValue(response.getBody(), new TypeReference<>() {});
                            return extractWorkflowResult(responseBody);
                        }
                        return extractStreamingWorkflowResult(response);
                    }
            );
        } catch (RestClientResponseException e) {
            String responseBody = e.getResponseBodyAsString();
            String diagnostic = diagnoseWorkflowError(responseBody);
            log.error("Dify avatar workflow failed: status={}, diagnostic={}, response={}",
                    e.getStatusCode(), diagnostic, abbreviate(responseBody, 2000), e);
            throw new RuntimeException("Dify shuziren_video workflow failed: " + diagnostic, e);
        } catch (Exception e) {
            log.error("Dify avatar workflow failed: error={}", e.getMessage(), e);
            throw new RuntimeException("Dify shuziren_video workflow failed: " + e.getMessage(), e);
        }
    }

    @SuppressWarnings("unchecked")
    private WorkflowRunResult extractStreamingWorkflowResult(org.springframework.http.client.ClientHttpResponse response) {
        WorkflowRunResult lastResult = null;
        String lastEvent = null;
        String lastError = null;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(response.getBody(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank() || line.startsWith(":")) {
                    continue;
                }
                if (line.startsWith("event:")) {
                    lastEvent = line.substring("event:".length()).trim();
                    continue;
                }
                if (!line.startsWith("data:")) {
                    continue;
                }

                String json = line.substring("data:".length()).trim();
                if (json.isBlank() || "[DONE]".equals(json)) {
                    continue;
                }
                Map<String, Object> event = objectMapper.readValue(json, new TypeReference<>() {});
                String eventName = stringValue(event.getOrDefault("event", lastEvent));
                Object data = event.get("data");
                Map<String, Object> dataMap = data instanceof Map<?, ?> map
                        ? (Map<String, Object>) map
                        : event;

                String status = stringValue(dataMap.get("status"));
                String error = stringValue(dataMap.get("error"));
                String taskId = stringValue(dataMap.get("task_id"));
                String workflowRunId = stringValue(dataMap.get("workflow_run_id"));
                if (!isBlank(error)) {
                    lastError = error;
                }

                if ("error".equalsIgnoreCase(eventName) || isFailedStatus(status)) {
                    throw new RuntimeException("Dify workflow " + compactStatus(status, error, taskId, workflowRunId)
                            + ". " + diagnoseWorkflowError(error));
                }

                if ("workflow_finished".equalsIgnoreCase(eventName)) {
                    Map<String, Object> outputs = Collections.emptyMap();
                    Object rawOutputs = dataMap.get("outputs");
                    if (rawOutputs instanceof Map<?, ?> outputMap) {
                        outputs = (Map<String, Object>) outputMap;
                    }
                    lastResult = new WorkflowRunResult(outputs, status, error, taskId, workflowRunId);
                    break;
                }
            }
        } catch (Exception e) {
            if (e instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new RuntimeException("Failed to read Dify streaming response: " + e.getMessage(), e);
        }

        if (lastResult == null) {
            throw new RuntimeException("Dify streaming response ended before workflow_finished. lastError="
                    + emptyToDash(diagnoseWorkflowError(lastError)));
        }
        return lastResult;
    }

    @SuppressWarnings("unchecked")
    private WorkflowRunResult extractWorkflowResult(Map<String, Object> responseBody) {
        if (responseBody == null) {
            throw new RuntimeException("Dify workflow returned empty response");
        }
        Object data = responseBody.get("data");
        if (data instanceof Map<?, ?> dataMap) {
            Map<String, Object> typedData = (Map<String, Object>) dataMap;
            String status = stringValue(typedData.get("status"));
            String error = stringValue(typedData.get("error"));
            String taskId = stringValue(typedData.get("task_id"));
            String workflowRunId = stringValue(typedData.get("workflow_run_id"));
            Map<String, Object> outputs = Collections.emptyMap();
            Object rawOutputs = typedData.get("outputs");
            if (rawOutputs instanceof Map<?, ?> outputMap) {
                outputs = (Map<String, Object>) outputMap;
            }

            if (isFailedStatus(status)) {
                throw new RuntimeException("Dify workflow " + compactStatus(status, error, taskId, workflowRunId)
                        + ". " + diagnoseWorkflowError(error));
            }
            return new WorkflowRunResult(outputs, status, error, taskId, workflowRunId);
        }
        Object outputs = responseBody.get("outputs");
        if (outputs instanceof Map<?, ?> outputMap) {
            return new WorkflowRunResult((Map<String, Object>) outputMap, null, null, null, null);
        }
        throw new RuntimeException("Dify workflow response missing outputs: " + abbreviate(responseBody.toString(), 2000));
    }

    private String firstString(Map<String, Object> outputs, String... keys) {
        for (String key : keys) {
            Object value = outputs.get(key);
            String found = firstUsefulString(value);
            if (!isBlank(found)) {
                return found;
            }
        }
        for (Object value : outputs.values()) {
            String nested = firstUsefulString(value);
            if (!isBlank(nested)) {
                return nested;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private String firstUsefulString(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof String s) {
            String trimmed = s.trim();
            if (trimmed.isEmpty()) {
                return null;
            }
            if (URL_PATTERN.matcher(trimmed).find() || trimmed.startsWith("r2://") || trimmed.startsWith("/")) {
                return trimmed;
            }
            return trimmed;
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> typedMap = (Map<String, Object>) map;
            String[] preferredKeys = {
                    "video_url", "videoUrl", "url", "file_url", "fileUrl", "remote_url", "download_url", "output"
            };
            for (String key : preferredKeys) {
                Object directValue = typedMap.get(key);
                if (directValue instanceof String directString && !directString.isBlank()) {
                    return directString.trim();
                }
            }
            for (String key : preferredKeys) {
                Object directValue = typedMap.get(key);
                if (directValue != null) {
                    String found = firstUsefulString(directValue);
                    if (!isBlank(found)) {
                        return found;
                    }
                }
            }
            for (Object nested : typedMap.values()) {
                String found = firstUsefulString(nested);
                if (!isBlank(found)) {
                    return found;
                }
            }
        }
        if (value instanceof Iterable<?> iterable) {
            for (Object nested : iterable) {
                String found = firstUsefulString(nested);
                if (!isBlank(found)) {
                    return found;
                }
            }
        }
        return null;
    }

    private String diagnoseWorkflowError(String rawError) {
        if (isBlank(rawError)) {
            return "empty error response";
        }
        String lower = rawError.toLowerCase();
        if (lower.contains("no space left on device")) {
            return "Dify workflow runtime has no disk space left. Clear the Dify sandbox/container temp storage, reduce intermediate file size, or redeploy/expand Dify storage before retrying.";
        }
        if (lower.contains("timeout") || lower.contains("504")) {
            return "Dify workflow timed out before returning a video. The task may still be running in Dify, or the workflow needs async/callback handling for long video generation. Raw error: "
                    + abbreviate(rawError, 1200);
        }
        return abbreviate(rawError, 1200);
    }

    private boolean isFailedStatus(String status) {
        if (status == null) {
            return false;
        }
        return "failed".equalsIgnoreCase(status)
                || "stopped".equalsIgnoreCase(status)
                || "error".equalsIgnoreCase(status);
    }

    private String compactStatus(String status, String error, String taskId, String workflowRunId) {
        return "status=" + status
                + ", taskId=" + emptyToDash(taskId)
                + ", workflowRunId=" + emptyToDash(workflowRunId)
                + ", error=" + emptyToDash(abbreviate(error, 1200));
    }

    private String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private String emptyToDash(String value) {
        return isBlank(value) ? "-" : value;
    }

    private String safeUrl(String value) {
        if (isBlank(value)) {
            return "-";
        }
        String stripped = value.split("\\?", 2)[0];
        return abbreviate(stripped, 160);
    }

    private String abbreviate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, Math.max(0, maxLength - 3)) + "...";
    }

    private RestTemplate restTemplate(Duration timeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        int millis = Math.toIntExact(timeout.toMillis());
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(millis);
        return new RestTemplate(factory);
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
            throw new IllegalStateException("Dify avatar generation provider config is missing");
        }
    }

    private record WorkflowRunResult(
            Map<String, Object> outputs,
            String status,
            String error,
            String taskId,
            String workflowRunId
    ) {
        String diagnostic() {
            return "status=" + (status == null ? "-" : status)
                    + ", taskId=" + (taskId == null || taskId.isBlank() ? "-" : taskId)
                    + ", workflowRunId=" + (workflowRunId == null || workflowRunId.isBlank() ? "-" : workflowRunId)
                    + ", error=" + (error == null || error.isBlank() ? "-" : error)
                    + ", outputs=" + outputs;
        }
    }
}
