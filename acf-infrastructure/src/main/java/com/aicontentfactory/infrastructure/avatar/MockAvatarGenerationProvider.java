package com.aicontentfactory.infrastructure.avatar;

import com.aicontentfactory.domain.avatar.service.AvatarGenerationProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Mock 数字人视频生成实现。
 * 模拟数字人视频生成，返回固定格式的 mock URL。
 */
@Slf4j
@Component
@Profile("test")
@ConditionalOnProperty(name = "ai.avatar-generation.default-provider", havingValue = "mock", matchIfMissing = false)
public class MockAvatarGenerationProvider implements AvatarGenerationProvider {

    @Override
    public String generateAvatar(String avatarProfileId, String audioUrl, String text) {
        String mockVideoUrl = "https://mock-video.local/avatar/" + UUID.randomUUID().toString() + ".mp4";
        log.info("Mock 数字人视频生成: avatarProfileId={}, audioUrl={}, videoUrl={}",
                avatarProfileId, audioUrl, mockVideoUrl);
        return mockVideoUrl;
    }
}
