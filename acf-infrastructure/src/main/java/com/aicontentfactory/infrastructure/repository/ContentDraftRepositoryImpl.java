package com.aicontentfactory.infrastructure.repository;

import com.aicontentfactory.domain.content.model.ContentDraft;
import com.aicontentfactory.domain.content.repository.ContentDraftRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 内容草稿仓储实现。
 * 将领域层的 ContentDraftRepository 接口适配到 MyBatis-Plus 的 ContentDraftDO/ContentDraftMapper。
 */
@Repository
@RequiredArgsConstructor
public class ContentDraftRepositoryImpl implements ContentDraftRepository {

    private final ContentDraftMapper contentDraftMapper;

    @Override
    public Optional<ContentDraft> findById(Long id) {
        ContentDraftDO draftDO = contentDraftMapper.selectById(id);
        return Optional.ofNullable(draftDO).map(this::toDomain);
    }

    @Override
    public Optional<ContentDraft> findByTraceId(String traceId) {
        ContentDraftDO draftDO = contentDraftMapper.selectOne(
                new LambdaQueryWrapper<ContentDraftDO>().eq(ContentDraftDO::getTraceId, traceId));
        return Optional.ofNullable(draftDO).map(this::toDomain);
    }

    @Override
    public ContentDraft save(ContentDraft draft) {
        ContentDraftDO draftDO = toDO(draft);
        if (draft.getId() == null) {
            contentDraftMapper.insert(draftDO);
        } else {
            contentDraftMapper.updateById(draftDO);
        }
        return toDomain(draftDO);
    }

    private ContentDraft toDomain(ContentDraftDO d) {
        return ContentDraft.builder()
                .id(d.getId())
                .userId(d.getUserId())
                .traceId(d.getTraceId())
                .sourceType(d.getSourceType())
                .referenceUrl(d.getReferenceUrl())
                .videoTitle(d.getVideoTitle())
                .author(d.getAuthor())
                .rawText(d.getRawText())
                .rewrittenText(d.getRewrittenText())
                .optimizationPlatform(d.getOptimizationPlatform())
                .legalReviewStatus(d.getLegalReviewStatus())
                .legalReviewComment(d.getLegalReviewComment())
                .language(d.getLanguage())
                .wordCount(d.getWordCount())
                .pipelineMode(d.getPipelineMode())
                .build();
    }

    private ContentDraftDO toDO(ContentDraft draft) {
        ContentDraftDO d = new ContentDraftDO();
        d.setId(draft.getId());
        d.setUserId(draft.getUserId());
        d.setTraceId(draft.getTraceId());
        d.setSourceType(draft.getSourceType());
        d.setReferenceUrl(draft.getReferenceUrl());
        d.setVideoTitle(draft.getVideoTitle());
        d.setAuthor(draft.getAuthor());
        d.setRawText(draft.getRawText());
        d.setRewrittenText(draft.getRewrittenText());
        d.setOptimizationPlatform(draft.getOptimizationPlatform());
        d.setLegalReviewStatus(draft.getLegalReviewStatus());
        d.setLegalReviewComment(draft.getLegalReviewComment());
        d.setLanguage(draft.getLanguage());
        d.setWordCount(draft.getWordCount());
        d.setPipelineMode(draft.getPipelineMode());
        return d;
    }
}
