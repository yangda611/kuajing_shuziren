package com.aicontentfactory.infrastructure.repository;

import com.aicontentfactory.domain.avatar.model.AvatarClip;
import com.aicontentfactory.domain.avatar.repository.AvatarClipRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 数字人口播片段仓储实现。
 */
@Repository
@RequiredArgsConstructor
public class AvatarClipRepositoryImpl implements AvatarClipRepository {

    private final AvatarClipMapper avatarClipMapper;

    @Override
    public Optional<AvatarClip> findById(Long id) {
        AvatarClipDO clipDO = avatarClipMapper.selectById(id);
        return Optional.ofNullable(clipDO).map(this::toDomain);
    }

    @Override
    public List<AvatarClip> findByTraceId(String traceId) {
        List<AvatarClipDO> dos = avatarClipMapper.selectList(
                new LambdaQueryWrapper<AvatarClipDO>().eq(AvatarClipDO::getTraceId, traceId));
        return dos.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public AvatarClip save(AvatarClip clip) {
        AvatarClipDO clipDO = toDO(clip);
        if (clip.getId() == null) {
            avatarClipMapper.insert(clipDO);
        } else {
            avatarClipMapper.updateById(clipDO);
        }
        return toDomain(clipDO);
    }

    private AvatarClip toDomain(AvatarClipDO d) {
        return AvatarClip.builder()
                .id(d.getId())
                .traceId(d.getTraceId())
                .voiceClipId(d.getVoiceClipId())
                .avatarProfileId(d.getAvatarProfileId())
                .videoUrl(d.getVideoUrl())
                .status(d.getStatus())
                .expireTime(d.getExpireTime())
                .build();
    }

    private AvatarClipDO toDO(AvatarClip clip) {
        AvatarClipDO d = new AvatarClipDO();
        d.setId(clip.getId());
        d.setTraceId(clip.getTraceId());
        d.setVoiceClipId(clip.getVoiceClipId());
        d.setAvatarProfileId(clip.getAvatarProfileId());
        d.setVideoUrl(clip.getVideoUrl());
        d.setStatus(clip.getStatus());
        d.setExpireTime(clip.getExpireTime());
        return d;
    }
}
