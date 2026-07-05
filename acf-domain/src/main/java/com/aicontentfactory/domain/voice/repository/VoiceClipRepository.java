package com.aicontentfactory.domain.voice.repository;

import com.aicontentfactory.domain.voice.model.VoiceClip;

import java.util.List;
import java.util.Optional;

/**
 * 配音片段仓储领域接口。
 */
public interface VoiceClipRepository {
    Optional<VoiceClip> findById(Long id);
    List<VoiceClip> findByTraceId(String traceId);
    VoiceClip save(VoiceClip clip);
}
