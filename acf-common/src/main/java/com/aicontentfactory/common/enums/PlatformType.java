package com.aicontentfactory.common.enums;

import lombok.Getter;

/**
 * 发布平台类型。
 */
@Getter
public enum PlatformType {
    DOUYIN("douyin", "抖音"),
    KUAISHOU("kuaishou", "快手"),
    WECHAT_CHANNEL("wechat_channel", "视频号"),
    XIAOHONGSHU("xiaohongshu", "小红书");

    private final String code;
    private final String displayName;

    PlatformType(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }
}
