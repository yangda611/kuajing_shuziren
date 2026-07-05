package com.aicontentfactory.interfaces.publish.dto;

import com.aicontentfactory.domain.publish.model.PublishAccount;
import lombok.Value;

import java.time.LocalDateTime;

/**
 * 发布平台授权账号视图对象。
 */
@Value(staticConstructor = "of")
public class PublishAccountVO {
    Long id;
    Long userId;
    String platform;
    String platformAccountId;
    String status;
    LocalDateTime tokenExpireTime;
    String cookiesJson;

    public static PublishAccountVO from(PublishAccount account) {
        return PublishAccountVO.of(
                account.getId(),
                account.getUserId(),
                account.getPlatform() != null ? account.getPlatform().getCode() : null,
                account.getPlatformAccountId(),
                account.getStatus(),
                account.getTokenExpireTime(),
                account.getCookiesJson()
        );
    }
}
