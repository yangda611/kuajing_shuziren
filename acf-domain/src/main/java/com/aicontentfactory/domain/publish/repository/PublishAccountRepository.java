package com.aicontentfactory.domain.publish.repository;

import com.aicontentfactory.common.enums.PlatformType;
import com.aicontentfactory.domain.publish.model.PublishAccount;

import java.util.List;
import java.util.Optional;

public interface PublishAccountRepository {
    List<PublishAccount> findByUserId(Long userId);
    Optional<PublishAccount> findById(Long id);
    Optional<PublishAccount> findByUserIdAndPlatform(Long userId, PlatformType platform);
    PublishAccount save(PublishAccount account);
}
