package com.aicontentfactory.domain.avatar.repository;

import com.aicontentfactory.domain.avatar.model.AvatarProfile;

import java.util.List;
import java.util.Optional;

/**
 * 数字人形象档案仓储领域接口。
 */
public interface AvatarProfileRepository {
    Optional<AvatarProfile> findById(Long id);
    List<AvatarProfile> findByUserId(Long userId);
    List<AvatarProfile> findVisible(Long userId);
    AvatarProfile save(AvatarProfile profile);
}
