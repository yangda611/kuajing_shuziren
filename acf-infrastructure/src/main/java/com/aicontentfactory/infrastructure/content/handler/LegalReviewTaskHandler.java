package com.aicontentfactory.infrastructure.content.handler;

import com.aicontentfactory.domain.content.model.ContentDraft;
import com.aicontentfactory.domain.content.repository.ContentDraftRepository;
import com.aicontentfactory.domain.content.service.LegalReviewProvider;
import com.aicontentfactory.domain.content.service.LegalReviewProvider.LegalReviewResult;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 法务审核任务处理器。
 * 处理 LEGAL_REVIEW 类型任务。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LegalReviewTaskHandler implements TaskHandler {

    private final ContentDraftRepository contentDraftRepository;
    private final LegalReviewProvider legalReviewProvider;

    @Override
    public boolean supports(String taskType) {
        return "LEGAL_REVIEW".equals(taskType);
    }

    @Override
    public String execute(TaskJob job) {
        try {
            String bizId = job.getBizId();
            Long draftId = Long.parseLong(bizId);
            ContentDraft draft = contentDraftRepository.findById(draftId)
                    .orElseThrow(() -> new RuntimeException("ContentDraft not found: " + draftId));

            String textToReview = draft.getRewrittenText() != null ? draft.getRewrittenText() : draft.getRawText();
            LegalReviewResult result = legalReviewProvider.review(textToReview);
            draft.setLegalReviewResult(result.status(), result.comment());
            contentDraftRepository.save(draft);

            log.info("法务审核完成: draftId={}, status={}", draftId, result.status());
            return "{\"draftId\":" + draftId + ",\"status\":\"" + result.status() + "\"}";
        } catch (Exception e) {
            log.error("法务审核失败: jobId={}", job.getId(), e);
            throw new RuntimeException(e);
        }
    }
}
