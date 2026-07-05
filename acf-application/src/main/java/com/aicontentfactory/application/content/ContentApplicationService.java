package com.aicontentfactory.application.content;

import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import com.aicontentfactory.domain.content.model.ContentDraft;
import com.aicontentfactory.domain.content.repository.ContentDraftRepository;
import com.aicontentfactory.domain.content.service.VideoParseProvider;
import com.aicontentfactory.domain.content.service.VideoParseProvider.VideoParseResult;
import com.aicontentfactory.domain.content.util.LanguageDetector;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskQueueService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * 内容流水线应用服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ContentApplicationService {

    private final ContentDraftRepository contentDraftRepository;
    private final TaskQueueService taskQueueService;
    private final VideoParseProvider videoParseProvider;

    @Transactional
    public ContentDraft parse(Long userId, String sourceType, String referenceUrl,
                              String rawText, String language, String pipelineMode) {
        String traceId = UUID.randomUUID().toString();
        String actualSourceType = sourceType;
        String finalRawText = rawText;
        String detectedLanguage = language != null && !language.isBlank() ? language : "zh";
        String finalReferenceUrl = referenceUrl;
        String videoTitle = null;
        String author = null;

        if ("PARSE_VIDEO".equals(sourceType) && referenceUrl != null && !referenceUrl.isBlank()) {
            VideoParseResult parseResult;
            try {
                parseResult = videoParseProvider.parse(referenceUrl);
            } catch (RuntimeException e) {
                throw new BizException(ErrorCode.PARAM_INVALID, e.getMessage());
            }
            finalRawText = parseResult.text();
            if (parseResult.language() != null && !parseResult.language().isBlank()) {
                detectedLanguage = parseResult.language();
            }
            videoTitle = parseResult.title();
            author = parseResult.author();
            actualSourceType = "PARSE_VIDEO";
        } else if (rawText != null && !rawText.isBlank()) {
            actualSourceType = "TEXT_ONLY";
        } else {
            finalReferenceUrl = null;
        }

        detectedLanguage = LanguageDetector.detect(finalRawText, detectedLanguage);

        ContentDraft draft = ContentDraft.builder()
                .userId(userId)
                .traceId(traceId)
                .sourceType(actualSourceType)
                .referenceUrl(finalReferenceUrl)
                .videoTitle(videoTitle)
                .author(author)
                .rawText(finalRawText)
                .legalReviewStatus("NONE")
                .language(detectedLanguage)
                .wordCount(finalRawText != null ? finalRawText.length() : 0)
                .pipelineMode(pipelineMode != null ? pipelineMode : "MANUAL")
                .build();

        draft = contentDraftRepository.save(draft);
        if (draft.getReferenceUrl() == null && finalReferenceUrl != null) {
            draft = ContentDraft.builder()
                    .id(draft.getId())
                    .userId(draft.getUserId())
                    .traceId(draft.getTraceId())
                    .sourceType(draft.getSourceType())
                    .referenceUrl(finalReferenceUrl)
                    .videoTitle(draft.getVideoTitle())
                    .author(draft.getAuthor())
                    .rawText(draft.getRawText())
                    .rewrittenText(draft.getRewrittenText())
                    .optimizationPlatform(draft.getOptimizationPlatform())
                    .legalReviewStatus(draft.getLegalReviewStatus())
                    .legalReviewComment(draft.getLegalReviewComment())
                    .language(draft.getLanguage())
                    .wordCount(draft.getWordCount())
                    .pipelineMode(draft.getPipelineMode())
                    .build();
        }

        log.info("内容草稿创建并已入队: draftId={}, traceId={}, sourceType={}", draft.getId(), traceId, actualSourceType);
        return draft;
    }

    @Transactional
    public void triggerRewrite(Long draftId, Long userId, String platform) {
        ContentDraft draft = contentDraftRepository.findById(draftId)
                .orElseThrow(() -> new BizException(ErrorCode.CONTENT_DRAFT_NOT_FOUND));
        if (platform == null || platform.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请选择文案优化平台专家");
        }

        TaskJob job = TaskJob.create("CONTENT_REWRITE", String.valueOf(draft.getId()),
                draft.getTraceId(), "{\"draftId\":" + draft.getId() + ",\"platform\":\"" + platform + "\"}");
        taskQueueService.enqueue(job);

        log.info("手动触发文案改写: draftId={}, traceId={}, platform={}", draftId, draft.getTraceId(), platform);
    }

    @Transactional
    public ContentDraft saveRewrittenText(Long draftId, String rewrittenText) {
        ContentDraft draft = contentDraftRepository.findById(draftId)
                .orElseThrow(() -> new BizException(ErrorCode.CONTENT_DRAFT_NOT_FOUND));
        draft.setRewrittenText(rewrittenText);
        return contentDraftRepository.save(draft);
    }

    @Transactional
    public void triggerLegalReview(Long draftId, Long userId) {
        ContentDraft draft = contentDraftRepository.findById(draftId)
                .orElseThrow(() -> new BizException(ErrorCode.CONTENT_DRAFT_NOT_FOUND));

        TaskJob job = TaskJob.create("LEGAL_REVIEW", String.valueOf(draft.getId()),
                draft.getTraceId(), "{\"draftId\":" + draft.getId() + "}");
        taskQueueService.enqueue(job);

        log.info("手动触发法务审核: draftId={}, traceId={}", draftId, draft.getTraceId());
    }

    public ContentDraft getByTraceId(String traceId) {
        return contentDraftRepository.findByTraceId(traceId)
                .orElseThrow(() -> new BizException(ErrorCode.CONTENT_DRAFT_NOT_FOUND));
    }
}
