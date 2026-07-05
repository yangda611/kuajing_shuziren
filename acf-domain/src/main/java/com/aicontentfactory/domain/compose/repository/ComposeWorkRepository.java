package com.aicontentfactory.domain.compose.repository;

import com.aicontentfactory.domain.compose.model.ComposeWork;

import java.util.List;
import java.util.Optional;

/**
 * 成片合成作品仓储领域接口。
 */
public interface ComposeWorkRepository {
    Optional<ComposeWork> findById(Long id);
    List<ComposeWork> findByTraceId(String traceId);
    ComposeWork save(ComposeWork work);
}
