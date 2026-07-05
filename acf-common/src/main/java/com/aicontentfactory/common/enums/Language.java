package com.aicontentfactory.common.enums;

import lombok.Getter;

/**
 * 目标语言枚举。
 */
@Getter
public enum Language {
    ZH("zh", "中文"),
    EN("en", "English"),
    JA("ja", "日本语"),
    KO("ko", "韩语"),
    ES("es", "Español"),
    FR("fr", "Français");

    private final String code;
    private final String displayName;

    Language(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }
}
