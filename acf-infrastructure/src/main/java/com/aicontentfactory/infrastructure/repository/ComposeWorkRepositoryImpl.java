package com.aicontentfactory.infrastructure.repository;

import com.aicontentfactory.domain.compose.model.ComposeWork;
import com.aicontentfactory.domain.compose.repository.ComposeWorkRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 成片合成作品仓储实现。
 */
@Repository
@RequiredArgsConstructor
public class ComposeWorkRepositoryImpl implements ComposeWorkRepository {

    private final ComposeWorkMapper composeWorkMapper;

    @Override
    public Optional<ComposeWork> findById(Long id) {
        ComposeWorkDO workDO = composeWorkMapper.selectById(id);
        return Optional.ofNullable(workDO).map(this::toDomain);
    }

    @Override
    public List<ComposeWork> findByTraceId(String traceId) {
        List<ComposeWorkDO> dos = composeWorkMapper.selectList(
                new LambdaQueryWrapper<ComposeWorkDO>().eq(ComposeWorkDO::getTraceId, traceId));
        return dos.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public ComposeWork save(ComposeWork work) {
        ComposeWorkDO workDO = toDO(work);
        if (work.getId() == null) {
            composeWorkMapper.insert(workDO);
        } else {
            composeWorkMapper.updateById(workDO);
        }
        return toDomain(workDO);
    }

    private ComposeWork toDomain(ComposeWorkDO d) {
        return ComposeWork.builder()
                .id(d.getId())
                .traceId(d.getTraceId())
                .avatarClipId(d.getAvatarClipId())
                .coverTitle(d.getCoverTitle())
                .coverSubtitle(d.getCoverSubtitle())
                .subtitleText(d.getSubtitleText())
                .subtitleLanguage(d.getSubtitleLanguage())
                .bgmMaterialId(d.getBgmMaterialId())
                .templateCode(d.getTemplateCode())
                .smartClipEnabled(d.getSmartClipEnabled())
                .finalVideoUrl(d.getFinalVideoUrl())
                .status(d.getStatus())
                .expireTime(d.getExpireTime())
                .build();
    }

    private ComposeWorkDO toDO(ComposeWork work) {
        ComposeWorkDO d = new ComposeWorkDO();
        d.setId(work.getId());
        d.setTraceId(work.getTraceId());
        d.setAvatarClipId(work.getAvatarClipId());
        d.setCoverTitle(work.getCoverTitle());
        d.setCoverSubtitle(work.getCoverSubtitle());
        d.setSubtitleText(work.getSubtitleText());
        d.setSubtitleLanguage(work.getSubtitleLanguage());
        d.setBgmMaterialId(work.getBgmMaterialId());
        d.setTemplateCode(work.getTemplateCode());
        d.setSmartClipEnabled(work.getSmartClipEnabled());
        d.setFinalVideoUrl(work.getFinalVideoUrl());
        d.setStatus(work.getStatus());
        d.setExpireTime(work.getExpireTime());
        return d;
    }
}
