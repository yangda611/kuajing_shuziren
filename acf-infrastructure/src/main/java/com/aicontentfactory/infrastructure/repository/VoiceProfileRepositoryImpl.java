package com.aicontentfactory.infrastructure.repository;

import com.aicontentfactory.domain.voice.model.VoiceProfile;
import com.aicontentfactory.domain.voice.repository.VoiceProfileRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 音色档案仓储实现。
 */
@Repository
@RequiredArgsConstructor
public class VoiceProfileRepositoryImpl implements VoiceProfileRepository {

    private final VoiceProfileMapper voiceProfileMapper;

    @Override
    public Optional<VoiceProfile> findById(Long id) {
        VoiceProfileDO profileDO = voiceProfileMapper.selectById(id);
        return Optional.ofNullable(profileDO).map(this::toDomain);
    }

    @Override
    public List<VoiceProfile> findByUserId(Long userId) {
        List<VoiceProfileDO> dos = voiceProfileMapper.selectList(
                new LambdaQueryWrapper<VoiceProfileDO>().eq(VoiceProfileDO::getUserId, userId));
        return dos.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public VoiceProfile save(VoiceProfile profile) {
        VoiceProfileDO profileDO = toDO(profile);
        if (profile.getId() == null) {
            voiceProfileMapper.insert(profileDO);
        } else {
            voiceProfileMapper.updateById(profileDO);
        }
        return toDomain(profileDO);
    }

    private VoiceProfile toDomain(VoiceProfileDO d) {
        return VoiceProfile.builder()
                .id(d.getId())
                .userId(d.getUserId())
                .name(d.getName())
                .sourceMaterialId(d.getSourceMaterialId())
                .supportedLanguages(d.getSupportedLanguages())
                .provider(d.getProvider())
                .providerVoiceId(d.getProviderVoiceId())
                .status(d.getStatus())
                .build();
    }

    private VoiceProfileDO toDO(VoiceProfile profile) {
        VoiceProfileDO d = new VoiceProfileDO();
        d.setId(profile.getId());
        d.setUserId(profile.getUserId());
        d.setName(profile.getName());
        d.setSourceMaterialId(profile.getSourceMaterialId());
        d.setSupportedLanguages(profile.getSupportedLanguages());
        d.setProvider(profile.getProvider());
        d.setProviderVoiceId(profile.getProviderVoiceId());
        d.setStatus(profile.getStatus());
        return d;
    }
}
