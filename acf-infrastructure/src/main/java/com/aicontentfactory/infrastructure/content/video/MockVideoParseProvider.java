package com.aicontentfactory.infrastructure.content.video;

import com.aicontentfactory.domain.content.service.VideoParseProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Mock 视频解析实现。
 * 不实际调用视频解析服务，返回一段固定模拟文案。
 */
@Slf4j
@Component
@Profile("test")
@ConditionalOnProperty(name = "ai.video-parse.default-provider", havingValue = "mock", matchIfMissing = false)
public class MockVideoParseProvider implements VideoParseProvider {

    @Override
    public VideoParseResult parse(String videoUrl) {
        log.info("Mock 视频解析: videoUrl={}", videoUrl);
        return new VideoParseResult(
                "【视频解析结果】这是一段从参考视频中提取的文案内容，供AI改写使用。",
                "zh",
                "Mock 视频标题",
                "Mock 作者"
        );
    }
}
