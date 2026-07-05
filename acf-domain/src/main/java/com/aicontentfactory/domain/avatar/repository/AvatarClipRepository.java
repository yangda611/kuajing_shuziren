package com.aicontentfactory.domain.avatar.repository;

import com.aicontentfactory.domain.avatar.model.AvatarClip;

import java.util.List;
import java.util.Optional;

/**
 * 数字人口播片段仓储领域接口。
 */
public interface AvatarClipRepository {
    Optional<AvatarClip> findById(Long id);
    List<AvatarClip> findByTraceId(String traceId);
    AvatarClip save(AvatarClip clip);
}
