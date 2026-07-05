package com.aicontentfactory.infrastructure.repository;

import com.aicontentfactory.domain.material.model.Material;
import com.aicontentfactory.domain.material.repository.MaterialRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 素材仓储实现。
 */
@Repository
@RequiredArgsConstructor
public class MaterialRepositoryImpl implements MaterialRepository {

    private final MaterialMapper materialMapper;

    @Override
    public Optional<Material> findById(Long id) {
        MaterialDO materialDO = materialMapper.selectById(id);
        return Optional.ofNullable(materialDO).map(this::toDomain);
    }

    @Override
    public List<Material> findByUserIdAndType(Long userId, String type) {
        LambdaQueryWrapper<MaterialDO> query = new LambdaQueryWrapper<MaterialDO>()
                .eq(MaterialDO::getUserId, userId);
        if (type != null && !type.isBlank()) {
            query.eq(MaterialDO::getType, type);
        }
        query.orderByDesc(MaterialDO::getCreateTime);
        return materialMapper.selectList(query).stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<Material> findByUserId(Long userId) {
        return findByUserIdAndType(userId, null);
    }

    @Override
    public Material save(Material material) {
        MaterialDO materialDO = toDO(material);
        if (material.getId() == null) {
            materialMapper.insert(materialDO);
        } else {
            materialMapper.updateById(materialDO);
        }
        return toDomain(materialDO);
    }

    private Material toDomain(MaterialDO d) {
        return Material.builder()
                .id(d.getId())
                .userId(d.getUserId())
                .type(d.getType())
                .url(d.getUrl())
                .durationSeconds(d.getDurationSeconds())
                .expireTime(d.getExpireTime())
                .createTime(d.getCreateTime())
                .updateTime(d.getUpdateTime())
                .deleted(d.getDeleted() != null && d.getDeleted() == 1)
                .build();
    }

    private MaterialDO toDO(Material material) {
        MaterialDO d = new MaterialDO();
        d.setId(material.getId());
        d.setUserId(material.getUserId());
        d.setType(material.getType());
        d.setUrl(material.getUrl());
        d.setDurationSeconds(material.getDurationSeconds());
        d.setExpireTime(material.getExpireTime());
        return d;
    }
}
