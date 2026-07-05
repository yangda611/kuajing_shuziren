package com.aicontentfactory.infrastructure.publish;

import com.aicontentfactory.common.enums.PlatformType;
import lombok.Getter;

import java.util.Map;

/**
 * 各平台发布页面的 CSS 选择器配置。
 * 每个平台配置了发布页 URL、上传按钮、标题输入框、话题标签输入框、提交按钮的选择器。
 * 由于中文平台页面结构频繁变动，这些配置需要在页面变化时更新。
 */
@Getter
public class PlatformPublishConfig {

    private final String publishUrl;
    private final String fileInputSelector;
    private final String titleInputSelector;
    private final String hashtagInputSelector;
    private final String submitButtonSelector;
    private final String successIndicatorSelector;
    private final String coverInputSelector;

    public PlatformPublishConfig(String publishUrl, String fileInputSelector, String titleInputSelector,
                                 String hashtagInputSelector, String submitButtonSelector,
                                 String successIndicatorSelector, String coverInputSelector) {
        this.publishUrl = publishUrl;
        this.fileInputSelector = fileInputSelector;
        this.titleInputSelector = titleInputSelector;
        this.hashtagInputSelector = hashtagInputSelector;
        this.submitButtonSelector = submitButtonSelector;
        this.successIndicatorSelector = successIndicatorSelector;
        this.coverInputSelector = coverInputSelector;
    }

    /**
     * 平台配置映射表。
     * 选择器基于 2026 年各平台创作者中心的 DOM 结构。
     */
    public static final Map<PlatformType, PlatformPublishConfig> CONFIGS = Map.of(
            PlatformType.DOUYIN, new PlatformPublishConfig(
                    /* publishUrl             */ "https://creator.douyin.com/creator-micro/content/upload",
                    /* fileInputSelector      */ "input[type='file'][accept*='video']",
                    /* titleInputSelector     */ "input[placeholder*='标题']",
                    /* hashtagInputSelector   */ "input[placeholder*='话题']",
                    /* submitButtonSelector   */ "button:has-text('发布')",
                    /* successIndicatorSelector */ ".publish-success, .upload-success",
                    /* coverInputSelector     */ "input[type='file'][accept*='image']"
            ),
            PlatformType.KUAISHOU, new PlatformPublishConfig(
                    /* publishUrl             */ "https://cp.kuaishou.com/article/publish/video",
                    /* fileInputSelector      */ "input[type='file'][accept*='video']",
                    /* titleInputSelector     */ "textarea[placeholder*='标题'], input[placeholder*='标题']",
                    /* hashtagInputSelector   */ "input[placeholder*='标签'], input[placeholder*='话题']",
                    /* submitButtonSelector   */ "button:has-text('发布')",
                    /* successIndicatorSelector */ ".publish-success, .success-tip",
                    /* coverInputSelector     */ "input[type='file'][accept*='image']"
            ),
            PlatformType.WECHAT_CHANNEL, new PlatformPublishConfig(
                    /* publishUrl             */ "https://channels.weixin.qq.com/platform/post/create",
                    /* fileInputSelector      */ "input[type='file'][accept*='video']",
                    /* titleInputSelector     */ "textarea[placeholder*='描述'], textarea[placeholder*='标题'], input[placeholder*='描述']",
                    /* hashtagInputSelector   */ "input[placeholder*='话题'], input[placeholder*='标签']",
                    /* submitButtonSelector   */ "button:has-text('发表'), button:has-text('发布')",
                    /* successIndicatorSelector */ ".weui-desktop-toast, .success-tip",
                    /* coverInputSelector     */ "input[type='file'][accept*='image']"
            ),
            PlatformType.XIAOHONGSHU, new PlatformPublishConfig(
                    /* publishUrl             */ "https://creator.xiaohongshu.com/publish/publish",
                    /* fileInputSelector      */ "input[type='file'][accept*='video']",
                    /* titleInputSelector     */ "input[placeholder*='标题']",
                    /* hashtagInputSelector   */ "input[placeholder*='话题'], input[placeholder*='标签']",
                    /* submitButtonSelector   */ "button:has-text('发布'), button:has-text('发布笔记')",
                    /* successIndicatorSelector */ ".publish-success, .success-modal",
                    /* coverInputSelector     */ "input[type='file'][accept*='image']"
            )
    );

    /**
     * 获取指定平台配置。
     */
    public static PlatformPublishConfig forPlatform(PlatformType platform) {
        PlatformPublishConfig config = CONFIGS.get(platform);
        if (config == null) {
            throw new IllegalArgumentException("No publish config for platform: " + platform);
        }
        return config;
    }
}
