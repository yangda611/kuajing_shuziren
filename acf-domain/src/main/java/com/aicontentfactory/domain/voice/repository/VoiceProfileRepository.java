package com.aicontentfactory.domain.voice.repository;

import com.aicontentfactory.domain.voice.model.VoiceProfile;

import java.util.List;
import java.util.Optional;

/**
 * 音色档案仓储领域接口。
 */
public interface VoiceProfileRepository {
    Optional<VoiceProfile> findById(Long id);
    List<VoiceProfile> findByUserId(Long userId);
    VoiceProfile save(VoiceProfile profile);
}
