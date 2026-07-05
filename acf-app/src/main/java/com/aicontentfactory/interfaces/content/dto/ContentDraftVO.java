package com.aicontentfactory.interfaces.content.dto;

import com.aicontentfactory.domain.content.model.ContentDraft;
import lombok.Value;

/**
 * 内容草稿视图对象。
 */
@Value(staticConstructor = "of")
public class ContentDraftVO {
    Long id;
    Long userId;
    String traceId;
    String sourceType;
    String referenceUrl;
    String videoTitle;
    String author;
    String rawText;
    String rewrittenText;
    String optimizationPlatform;
    String legalReviewStatus;
    String legalReviewComment;
    String language;
    Integer wordCount;
    String pipelineMode;

    public static ContentDraftVO from(ContentDraft draft) {
        return ContentDraftVO.of(
                draft.getId(),
                draft.getUserId(),
                draft.getTraceId(),
                draft.getSourceType(),
                draft.getReferenceUrl(),
                draft.getVideoTitle(),
                draft.getAuthor(),
                draft.getRawText(),
                draft.getRewrittenText(),
                draft.getOptimizationPlatform(),
                draft.getLegalReviewStatus(),
                draft.getLegalReviewComment(),
                draft.getLanguage(),
                draft.getWordCount(),
                draft.getPipelineMode()
        );
    }
}
