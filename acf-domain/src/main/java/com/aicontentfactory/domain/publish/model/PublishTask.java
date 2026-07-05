package com.aicontentfactory.domain.publish.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/**
 * 发布任务实体。
 *
 * 映射数据库 t_publish_task 表，每条记录代表一次"将合成作品发布到指定平台账号"的操作。
 *
 * 发布模式（publishMode）：
 *   MANUAL  - 手动发布：系统生成预览，用户确认后点击"发布"
 *   AUTO    - 自动发布：合成完成后自动发布，无需人工确认
 *   SCHEDULED - 定时发布：用户指定发布时间（预留功能）
 *
 * 状态流转：
 *   PENDING → SUCCESS  (发布成功)
 *   PENDING → FAILED   (发布失败，failReason 记录原因)
 *
 * 为什么只有 PENDING 和 SUCCESS/FAILED，没有 RUNNING 状态？
 *   - 发布操作由发布模块同步执行（浏览器模拟或 API 调用），耗时通常 < 30 秒
 *   - 同步执行时不需要"执行中"中间状态
 *   - 未来支持定时发布（SCHEDULED）时可能引入 RUNNING
 */
@Getter
@AllArgsConstructor
@Builder
public class PublishTask {
    /** 数据库自增主键 */
    private Long id;
    /** 全链路追踪 ID，关联上游的内容草稿和合成作品 */
    private String traceId;
    /** 待发布的合成作品 ID（关联 compose 模块的产出） */
    private Long composeWorkId;
    /** 用于发布的平台账号 ID（关联 PublishAccount） */
    private Long publishAccountId;
    /** 发布标题（最终发布到平台上的标题，已包含原文案改写+SEO 优化结果） */
    private String publishTitle;
    /**
     * 话题标签（hashtags），以逗号分隔，如 "跨境电商,数字人,AI工具"
     * 这些标签会随视频/图文一起发布到平台，用于提高内容曝光
     */
    private String hashtags;
    /**
     * 发布模式：
     *   MANUAL  - 手动发布
     *   AUTO    - 自动发布
     *   SCHEDULED - 定时发布（预留）
     */
    private String publishMode;
    /**
     * 平台侧发布后的内容 ID。
     * 抖音、快手等平台会给每条内容分配唯一 ID，记录后可用于后续数据追踪。
     * 发布前为 null，发布成功后填充。
     */
    private String platformPostId;
    /**
     * 任务状态：
     *   PENDING - 待发布
     *   SUCCESS - 发布成功
     *   FAILED  - 发布失败
     */
    private String status;
    /** 失败原因（FAILED 时填充，如"Cookie 已过期""平台反爬拦截""网络超时"） */
    private String failReason;

    /**
     * 创建发布任务（静态工厂方法）。
     *
     * publishMode 默认值为什么是 "MANUAL"？
     *   - Manual 模式更安全：发布前可预览检查内容有无违规
     *   - 跨境内容涉及不同国家的广告法合规，人工确认后再发布降低风险
     *   - 如果用户明确选择自动发布，publishMode 可传 "AUTO"
     *
     * @param traceId 全链路追踪 ID
     * @param composeWorkId 合成作品 ID
     * @param publishAccountId 发布账号 ID
     * @param publishTitle 发布标题
     * @param hashtags 话题标签（逗号分隔）
     * @param publishMode 发布模式（null 则默认 MANUAL）
     * @return PENDING 状态的发布任务
     */
    public static PublishTask create(String traceId, Long composeWorkId, Long publishAccountId,
                                     String publishTitle, String hashtags, String publishMode) {
        return PublishTask.builder()
                .traceId(traceId)
                .composeWorkId(composeWorkId)
                .publishAccountId(publishAccountId)
                .publishTitle(publishTitle)
                .hashtags(hashtags)
                .publishMode(publishMode != null ? publishMode : "MANUAL")
                .status("PENDING")
                .build();
    }

    /**
     * 标记发布成功，记录平台返回的内容 ID。
     *
     * 为什么需要 platformPostId？
     *   - 用于后续查询内容在平台上的表现数据（播放量、点赞、评论）
     *   - 用于生成发布报告和 ROI 分析
     *   - 如果发布后需要修改/删除，需要知道平台侧 ID
     *
     * @param platformPostId 平台返回的内容 ID
     */
    public void markSuccess(String platformPostId) {
        this.platformPostId = platformPostId;
        this.status = "SUCCESS";
    }

    /**
     * 标记发布失败并记录失败原因。
     *
     * 常见失败原因及处理方式：
     *   "Cookie 已过期"     → 通知用户更新 Cookie
     *   "平台反爬拦截"       → 延迟重试（由 TaskQueue 管理）
     *   "网络超时"          → 自动重试
     *   "内容违规被拒"       → 通知用户修改内容
     *   "账号被禁言/封禁"    → 标记 PublishAccount 为 EXPIRED
     *
     * @param failReason 失败原因描述
     */
    public void markFailed(String failReason) {
        this.status = "FAILED";
        this.failReason = failReason;
    }
}
