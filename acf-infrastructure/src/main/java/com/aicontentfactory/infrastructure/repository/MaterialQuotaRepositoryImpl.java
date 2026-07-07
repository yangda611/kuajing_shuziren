package com.aicontentfactory.infrastructure.repository;

import com.aicontentfactory.domain.material.model.MaterialQuota;
import com.aicontentfactory.domain.material.repository.MaterialQuotaRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MaterialQuotaRepositoryImpl implements MaterialQuotaRepository {

    private final MaterialQuotaMapper mapper;

    @Override
    public Optional<MaterialQuota> findByUserId(Long userId) {
        MaterialQuotaDO d = mapper.selectOne(new LambdaQueryWrapper<MaterialQuotaDO>()
                .eq(MaterialQuotaDO::getUserId, userId));
        return Optional.ofNullable(d).map(this::toDomain);
    }

    @Override
    public MaterialQuota save(MaterialQuota quota) {
        MaterialQuotaDO d = toDO(quota);
        if (quota.getId() == null) {
            mapper.insert(d);
        } else {
            mapper.updateById(d);
        }
        return toDomain(d);
    }

    private MaterialQuota toDomain(MaterialQuotaDO d) {
        return MaterialQuota.builder()
                .id(d.getId())
                .userId(d.getUserId())
                .avatarVideoLimit(d.getAvatarVideoLimit())
                .audioLimit(d.getAudioLimit())
                .build();
    }

    private MaterialQuotaDO toDO(MaterialQuota quota) {
        MaterialQuotaDO d = new MaterialQuotaDO();
        d.setId(quota.getId());
        d.setUserId(quota.getUserId());
        d.setAvatarVideoLimit(quota.getAvatarVideoLimit());
        d.setAudioLimit(quota.getAudioLimit());
        return d;
    }
}
