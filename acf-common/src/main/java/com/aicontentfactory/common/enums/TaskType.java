package com.aicontentfactory.common.enums;

import lombok.Getter;

/**
 * 任务类型。
 * 自研队列按此类型路由到对应的 TaskHandler 实现，Pipeline 配置也以此值标识阶段。
 */
@Getter
public enum TaskType {
    CONTENT_REWRITE("content_rewrite", "文案改写"),
    LEGAL_REVIEW("legal_review", "法务审核"),
    VOICE_GEN("voice_gen", "声音生成"),
    AVATAR_GEN("avatar_gen", "形象生成"),
    COMPOSE("compose", "成片合成"),
    PUBLISH("publish", "发布");

    private final String code;
    private final String displayName;

    TaskType(String code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }
}
