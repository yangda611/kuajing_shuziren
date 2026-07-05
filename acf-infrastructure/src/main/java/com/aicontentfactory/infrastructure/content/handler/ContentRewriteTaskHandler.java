package com.aicontentfactory.infrastructure.content.handler;

import com.aicontentfactory.domain.content.model.ContentDraft;
import com.aicontentfactory.domain.content.repository.ContentDraftRepository;
import com.aicontentfactory.domain.content.service.TextGenerationProvider;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskHandler;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 文案改写任务处理器。
 * 处理 CONTENT_REWRITE 类型任务。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ContentRewriteTaskHandler implements TaskHandler {

    private final ContentDraftRepository contentDraftRepository;
    private final TextGenerationProvider textGenerationProvider;
    private final ObjectMapper objectMapper;

    @Override
    public boolean supports(String taskType) {
        return "CONTENT_REWRITE".equals(taskType);
    }

    @Override
    public String execute(TaskJob job) {
        try {
            String bizId = job.getBizId();
            Long draftId = Long.parseLong(bizId);
            ContentDraft draft = contentDraftRepository.findById(draftId)
                    .orElseThrow(() -> new RuntimeException("ContentDraft not found: " + draftId));

            String platform = readPlatform(job.getPayloadJson());
            String rewritten = textGenerationProvider.rewrite(
                    draft.getRawText(),
                    draft.getLanguage(),
                    platform
            );
            draft.setRewrittenText(rewritten);
            draft.setOptimizationPlatform(platform);
            contentDraftRepository.save(draft);

            log.info("文案改写完成: draftId={}, traceId={}", draftId, draft.getTraceId());
            return "{\"draftId\":" + draftId + ",\"rewrittenLength\":" + (rewritten != null ? rewritten.length() : 0) + "}";
        } catch (Exception e) {
            log.error("文案改写失败: jobId={}", job.getId(), e);
            throw new RuntimeException(e);
        }
    }

    private String readPlatform(String payloadJson) {
        try {
            Map<String, Object> payload = objectMapper.readValue(payloadJson, new TypeReference<>() {});
            Object platform = payload.get("platform");
            if (platform == null || platform.toString().isBlank()) {
                throw new IllegalArgumentException("缺少 platform");
            }
            return platform.toString();
        } catch (Exception e) {
            throw new IllegalArgumentException("文案优化任务缺少平台专家参数", e);
        }
    }
}
