package com.aicontentfactory.infrastructure.repository;

import com.aicontentfactory.common.enums.PlatformType;
import com.aicontentfactory.domain.publish.model.PublishAccount;
import com.aicontentfactory.domain.publish.repository.PublishAccountRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 发布平台授权账号仓储实现。
 */
@Repository
@RequiredArgsConstructor
public class PublishAccountRepositoryImpl implements PublishAccountRepository {

    private final PublishAccountMapper publishAccountMapper;

    @Override
    public List<PublishAccount> findByUserId(Long userId) {
        List<PublishAccountDO> dos = publishAccountMapper.selectList(
                new LambdaQueryWrapper<PublishAccountDO>().eq(PublishAccountDO::getUserId, userId));
        return dos.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public Optional<PublishAccount> findById(Long id) {
        PublishAccountDO d = publishAccountMapper.selectById(id);
        return Optional.ofNullable(d).map(this::toDomain);
    }

    @Override
    public Optional<PublishAccount> findByUserIdAndPlatform(Long userId, PlatformType platform) {
        PublishAccountDO d = publishAccountMapper.selectOne(
                new LambdaQueryWrapper<PublishAccountDO>()
                        .eq(PublishAccountDO::getUserId, userId)
                        .eq(PublishAccountDO::getPlatform, platform.getCode()));
        return Optional.ofNullable(d).map(this::toDomain);
    }

    @Override
    public PublishAccount save(PublishAccount account) {
        PublishAccountDO d = toDO(account);
        if (account.getId() == null) {
            publishAccountMapper.insert(d);
        } else {
            publishAccountMapper.updateById(d);
        }
        return toDomain(d);
    }

    private PublishAccount toDomain(PublishAccountDO d) {
        return PublishAccount.builder()
                .id(d.getId())
                .userId(d.getUserId())
                .platform(PlatformType.valueOf(d.getPlatform().toUpperCase()))
                .platformAccountId(d.getPlatformAccountId())
                .accessToken(d.getAccessToken())
                .refreshToken(d.getRefreshToken())
                .tokenExpireTime(d.getTokenExpireTime())
                .cookiesJson(d.getCookiesJson())
                .status(d.getStatus())
                .build();
    }

    private PublishAccountDO toDO(PublishAccount a) {
        PublishAccountDO d = new PublishAccountDO();
        d.setId(a.getId());
        d.setUserId(a.getUserId());
        d.setPlatform(a.getPlatform() != null ? a.getPlatform().getCode() : null);
        d.setPlatformAccountId(a.getPlatformAccountId());
        d.setAccessToken(a.getAccessToken());
        d.setRefreshToken(a.getRefreshToken());
        d.setTokenExpireTime(a.getTokenExpireTime());
        d.setCookiesJson(a.getCookiesJson());
        d.setStatus(a.getStatus());
        return d;
    }
}
