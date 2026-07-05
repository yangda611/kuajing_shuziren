package com.aicontentfactory.domain.content.repository;

import com.aicontentfactory.domain.content.model.ContentDraft;

import java.util.Optional;

/**
 * 内容草稿仓储领域接口。
 */
public interface ContentDraftRepository {
    Optional<ContentDraft> findById(Long id);
    Optional<ContentDraft> findByTraceId(String traceId);
    ContentDraft save(ContentDraft draft);
}
