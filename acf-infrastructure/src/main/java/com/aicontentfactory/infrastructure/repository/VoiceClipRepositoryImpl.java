package com.aicontentfactory.infrastructure.repository;

import com.aicontentfactory.domain.voice.model.VoiceClip;
import com.aicontentfactory.domain.voice.repository.VoiceClipRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 配音片段仓储实现。
 */
@Repository
@RequiredArgsConstructor
public class VoiceClipRepositoryImpl implements VoiceClipRepository {

    private final VoiceClipMapper voiceClipMapper;

    @Override
    public Optional<VoiceClip> findById(Long id) {
        VoiceClipDO clipDO = voiceClipMapper.selectById(id);
        return Optional.ofNullable(clipDO).map(this::toDomain);
    }

    @Override
    public List<VoiceClip> findByTraceId(String traceId) {
        List<VoiceClipDO> dos = voiceClipMapper.selectList(
                new LambdaQueryWrapper<VoiceClipDO>().eq(VoiceClipDO::getTraceId, traceId));
        return dos.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public VoiceClip save(VoiceClip clip) {
        VoiceClipDO clipDO = toDO(clip);
        if (clip.getId() == null) {
            voiceClipMapper.insert(clipDO);
        } else {
            voiceClipMapper.updateById(clipDO);
        }
        return toDomain(clipDO);
    }

    private VoiceClip toDomain(VoiceClipDO d) {
        return VoiceClip.builder()
                .id(d.getId())
                .traceId(d.getTraceId())
                .contentDraftId(d.getContentDraftId())
                .voiceProfileId(d.getVoiceProfileId())
                .emotion(d.getEmotion())
                .emotionWeight(d.getEmotionWeight())
                .speed(d.getSpeed())
                .language(d.getLanguage())
                .audioUrl(d.getAudioUrl())
                .status(d.getStatus())
                .expireTime(d.getExpireTime())
                .build();
    }

    private VoiceClipDO toDO(VoiceClip clip) {
        VoiceClipDO d = new VoiceClipDO();
        d.setId(clip.getId());
        d.setTraceId(clip.getTraceId());
        d.setContentDraftId(clip.getContentDraftId());
        d.setVoiceProfileId(clip.getVoiceProfileId());
        d.setEmotion(clip.getEmotion());
        d.setEmotionWeight(clip.getEmotionWeight());
        d.setSpeed(clip.getSpeed());
        d.setLanguage(clip.getLanguage());
        d.setAudioUrl(clip.getAudioUrl());
        d.setStatus(clip.getStatus());
        d.setExpireTime(clip.getExpireTime());
        return d;
    }
}
