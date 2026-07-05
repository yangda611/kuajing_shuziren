package com.aicontentfactory.common.enums;

/**
 * 任务生命周期状态。
 * PENDING 等待调度 → RUNNING 执行中 → SUCCESS 成功 / FAILED 失败可重试 / DEAD 死信不可重试
 */
public enum TaskStatus {
    PENDING, RUNNING, SUCCESS, FAILED, RETRYING, DEAD
}
