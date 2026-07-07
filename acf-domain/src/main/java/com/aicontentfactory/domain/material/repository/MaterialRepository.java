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
    List<Material> findVisible(Long userId, String scope, String type, String category);
    List<Material> findAdmin(String scope, String type, String category, Long ownerUserId, String status);
    long countUserMaterials(Long userId, String type);
    Optional<Material> findByEtagAndScope(String etag, String scope);
    Optional<Material> findByStorageKeyAndScope(String storageKey, String scope);
    Material save(Material material);
    void delete(Long id);
}
