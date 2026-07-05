package com.aicontentfactory.domain.publish.model;

import com.aicontentfactory.common.enums.PlatformType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@AllArgsConstructor
@Builder
public class PublishAccount {
    private Long id;
    private Long userId;
    private PlatformType platform;
    private String platformAccountId;
    private String accessToken;
    private String refreshToken;
    private LocalDateTime tokenExpireTime;
    private String cookiesJson;
    private String status;

    public static PublishAccount create(Long userId, PlatformType platform, String platformAccountId) {
        return PublishAccount.builder()
                .userId(userId)
                .platform(platform)
                .platformAccountId(platformAccountId)
                .status("ACTIVE")
                .build();
    }

    public void setTokens(String accessToken, String refreshToken, LocalDateTime tokenExpireTime) {
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.tokenExpireTime = tokenExpireTime;
    }

    public void setCookiesJson(String cookiesJson) {
        this.cookiesJson = cookiesJson;
    }

    public void markExpired() {
        this.status = "EXPIRED";
    }

    public void markRevoked() {
        this.status = "REVOKED";
    }
}
