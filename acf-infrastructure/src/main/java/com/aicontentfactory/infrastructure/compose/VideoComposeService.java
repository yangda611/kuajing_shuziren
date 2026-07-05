package com.aicontentfactory.infrastructure.compose;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.UUID;

/**
 * Mock 视频合成服务。
 * 模拟字幕渲染、BGM混音、模板应用、智能精剪、最终视频合成，
 * 返回固定格式的 mock URL。
 */
@Slf4j
@Component
public class VideoComposeService {

    private final boolean testProfile;

    public VideoComposeService(Environment environment) {
        this.testProfile = Arrays.asList(environment.getActiveProfiles()).contains("test");
    }

    /**
     * 合成最终视频。
     *
     * @param videoUrl         数字人原始视频地址
     * @param subtitleText     字幕文案
     * @param subtitleLanguage 字幕语言
     * @param bgmMaterialId    背景音乐素材ID（可为null）
     * @param templateCode     成片模板编码（可为null）
     * @param smartClip        是否启用智能精剪
     * @return 最终成片视频 URL
     */
    public String compose(String videoUrl, String subtitleText, String subtitleLanguage,
                          Long bgmMaterialId, String templateCode, boolean smartClip) {
        if (!testProfile) {
            throw new UnsupportedOperationException("Real video compose provider is not configured");
        }
        String mockUrl = "https://mock-video.local/compose/final_" + UUID.randomUUID() + ".mp4";
        log.info("Mock 视频合成: videoUrl={}, subtitleLang={}, bgmMaterialId={}, templateCode={}, smartClip={}, output={}",
                videoUrl, subtitleLanguage, bgmMaterialId, templateCode, smartClip, mockUrl);
        return mockUrl;
    }
}
