package com.aicontentfactory.infrastructure.repository;

import com.aicontentfactory.domain.avatar.model.AvatarProfile;
import com.aicontentfactory.domain.avatar.repository.AvatarProfileRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 数字人形象档案仓储实现。
 */
@Repository
@RequiredArgsConstructor
public class AvatarProfileRepositoryImpl implements AvatarProfileRepository {

    private final AvatarProfileMapper avatarProfileMapper;

    @Override
    public Optional<AvatarProfile> findById(Long id) {
        AvatarProfileDO profileDO = avatarProfileMapper.selectById(id);
        return Optional.ofNullable(profileDO).map(this::toDomain);
    }

    @Override
    public List<AvatarProfile> findByUserId(Long userId) {
        List<AvatarProfileDO> dos = avatarProfileMapper.selectList(
                new LambdaQueryWrapper<AvatarProfileDO>().eq(AvatarProfileDO::getUserId, userId));
        return dos.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<AvatarProfile> findVisible(Long userId) {
        List<AvatarProfileDO> dos = avatarProfileMapper.selectList(
                new LambdaQueryWrapper<AvatarProfileDO>()
                        .in(AvatarProfileDO::getUserId, 0L, userId)
                        .eq(AvatarProfileDO::getStatus, "READY")
                        .orderByAsc(AvatarProfileDO::getUserId)
                        .orderByDesc(AvatarProfileDO::getCreateTime));
        return dos.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public AvatarProfile save(AvatarProfile profile) {
        AvatarProfileDO profileDO = toDO(profile);
        if (profile.getId() == null) {
            avatarProfileMapper.insert(profileDO);
        } else {
            avatarProfileMapper.updateById(profileDO);
        }
        return toDomain(profileDO);
    }

    private AvatarProfile toDomain(AvatarProfileDO d) {
        return AvatarProfile.builder()
                .id(d.getId())
                .userId(d.getUserId())
                .name(d.getName())
                .sourceMaterialId(d.getSourceMaterialId())
                .provider(d.getProvider())
                .providerAvatarId(d.getProviderAvatarId())
                .status(d.getStatus())
                .build();
    }

    private AvatarProfileDO toDO(AvatarProfile profile) {
        AvatarProfileDO d = new AvatarProfileDO();
        d.setId(profile.getId());
        d.setUserId(profile.getUserId());
        d.setName(profile.getName());
        d.setSourceMaterialId(profile.getSourceMaterialId());
        d.setProvider(profile.getProvider());
        d.setProviderAvatarId(profile.getProviderAvatarId());
        d.setStatus(profile.getStatus());
        return d;
    }
}
