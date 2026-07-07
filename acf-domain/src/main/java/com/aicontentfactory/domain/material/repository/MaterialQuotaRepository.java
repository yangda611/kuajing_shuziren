package com.aicontentfactory.domain.material.repository;

import com.aicontentfactory.domain.material.model.MaterialQuota;

import java.util.Optional;

public interface MaterialQuotaRepository {
    Optional<MaterialQuota> findByUserId(Long userId);
    MaterialQuota save(MaterialQuota quota);
}
