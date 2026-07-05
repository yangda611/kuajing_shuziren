package com.aicontentfactory.domain.material.repository;

import com.aicontentfactory.domain.material.model.Material;

import java.util.List;
import java.util.Optional;

/**
 * 素材仓储。
 */
public interface MaterialRepository {
    Optional<Material> findById(Long id);
    List<Material> findByUserIdAndType(Long userId, String type);
    List<Material> findByUserId(Long userId);
    Material save(Material material);
}
