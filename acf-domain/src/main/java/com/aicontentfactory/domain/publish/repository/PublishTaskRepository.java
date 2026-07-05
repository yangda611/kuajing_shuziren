package com.aicontentfactory.domain.publish.repository;

import com.aicontentfactory.domain.publish.model.PublishTask;

import java.util.List;
import java.util.Optional;

/**
 * 发布任务仓储领域接口。
 */
public interface PublishTaskRepository {
    Optional<PublishTask> findById(Long id);
    List<PublishTask> findByTraceId(String traceId);
    PublishTask save(PublishTask task);
}
