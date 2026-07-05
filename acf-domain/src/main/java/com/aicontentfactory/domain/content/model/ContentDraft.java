package com.aicontentfactory.domain.content.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.util.UUID;

/**
 * 内容草稿聚合根（Aggregate Root）。
 *
 * 映射数据库 t_content_draft 表，承载从"文案解析"到"法务审核"的完整内容流水线状态。
 * 一条草稿在流水线中经历的状态：
 *   1. 创建草稿（原始文本入库）
 *   2. 文案改写（AI 润色/改写/翻译 → rewrittenText 有值）
 *   3. 法务审核（跨境合规检查 → legalReviewStatus 变为 PASS/REJECT）
 *   4. 进入合成与发布模块
 *
 * traceId 的作用：
 *   - 串联整条流水线上的所有操作（草稿 → 改写任务 → 审核任务 → 合成 → 发布）
 *   - 通过 traceId 可以追踪一个原始文案从创建到发布到各个平台的全过程
 *
 * pipelineMode 的含义：
 *   MANUAL  - 手动模式：用户逐步触发每一步
 *   AUTO    - 自动模式：创建后自动推进（解析→改写→审核→发布，无需人工干预）
 *   PARTIAL - 半自动：仅自动执行到法务审核，发布前需人工确认
 */
@Getter
@AllArgsConstructor
@Builder
public class ContentDraft {
    /** 数据库自增主键 */
    private Long id;
    /** 创建者用户 ID */
    private Long userId;
    /** 全链路追踪 ID（UUID），贯穿草稿→改写→审核→合成→发布 */
    private String traceId;
    /**
     * 内容来源类型：
     *   TEXT_ONLY   - 用户直接输入的文本
     *   PARSE_VIDEO - 从视频中解析出的文案
     *   URL_IMPORT  - 从 URL 导入的文案（预留）
     */
    private String sourceType;
    /** 视频/网页引用 URL（PARSE_VIDEO/URL_IMPORT 时有效） */
    private String referenceUrl;
    /** 视频标题（由分享链接解析服务返回） */
    private String videoTitle;
    /** 视频作者（由分享链接解析服务返回） */
    private String author;
    /** 原始文本（用户输入 或 视频解析结果） */
    private String rawText;
    /** AI 改写后的文本（改写任务完成后填充） */
    private String rewrittenText;
    /** 文案优化使用的平台专家：DOUYIN/KUAISHOU/WECHAT/XIAOHONGSHU */
    private String optimizationPlatform;
    /**
     * 法务审核状态：
     *   NONE   - 未审核
     *   PASS   - 审核通过，符合跨境法规要求
     *   REJECT - 审核拒绝，含违规项说明
     */
    private String legalReviewStatus;
    /** 法务审核意见（通过时为空，拒绝时说明具体违规点） */
    private String legalReviewComment;
    /** 语言代码：zh=中文, en=英文, ja=日文（用于 AI 文案翻译目标语言） */
    private String language;
    /** 文本字数（创建时自动计算 rawText.length()） */
    private Integer wordCount;
    /**
     * 流水线模式：
     *   MANUAL  - 手动模式（默认）
     *   AUTO    - 全自动模式
     *   PARTIAL - 半自动模式
     */
    private String pipelineMode;

    /**
     * 创建一份新的内容草稿（静态工厂方法）。
     *
     * traceId 的处理策略：
     *   - 传入 null → 自动生成 UUID → 适用于独立创建场景
     *   - 传入已有 traceId → 沿用 → 适用于同一流水线后续节点
     *
     * language 默认值为什么是 "zh"？
     *   - 本产品面向中国出海电商卖家，默认语言是中文
     *
     * legalReviewStatus 初始化为 "NONE"：
     *   - 创建时尚未审核
     *   - 与 "PASS" 区分开，前端可根据此状态判断是否需要展示"提交审核"按钮
     *
     * pipelineMode 默认值为什么是 "MANUAL"？
     *   - 大部分业务场景需要人工确认每一步（尤其是法务合规）
     *   - 全自动模式仅在用户明确选择时启用，避免未经审核的内容自动发布
     *
     * @param userId 创建者用户 ID
     * @param traceId 全链路追踪 ID（null 则自动生成）
     * @param sourceType 来源类型（TEXT_ONLY / PARSE_VIDEO）
     * @param rawText 原始文本内容
     * @param language 语言代码（null 则默认 "zh"）
     * @param pipelineMode 流水线模式（null 则默认 "MANUAL"）
     * @return 新建的草稿对象
     */
    public static ContentDraft create(Long userId, String traceId, String sourceType,
                                      String rawText, String language, String pipelineMode) {
        return ContentDraft.builder()
                .userId(userId)
                .traceId(traceId != null ? traceId : UUID.randomUUID().toString())
                .sourceType(sourceType)
                .rawText(rawText)
                .legalReviewStatus("NONE")
                .language(language != null ? language : "zh")
                .wordCount(rawText != null ? rawText.length() : 0)
                .optimizationPlatform(null)
                .pipelineMode(pipelineMode != null ? pipelineMode : "MANUAL")
                .build();
    }

    /**
     * 保存 AI 改写后的文案。
     *
     * 为什么不在工厂方法中一并设置？
     *   - 改写是由异步任务队列完成的，不是在创建时同步完成的
     *   - 草稿创建后先保存 rewriteText=null 的记录，任务完成后更新此字段
     *
     * @param rewrittenText AI 改写/润色/翻译后的文本
     */
    public void setRewrittenText(String rewrittenText) {
        this.rewrittenText = rewrittenText;
        this.legalReviewStatus = "NONE";
        this.legalReviewComment = null;
    }

    public void setOptimizationPlatform(String optimizationPlatform) {
        this.optimizationPlatform = optimizationPlatform;
    }

    /**
     * 更新法务审核结果。
     *
     * 为什么将 status 和 comment 作为一对参数？
     *   - 审核状态和审核意见是强关联的：PASS 时 comment 为空，REJECT 时必填
     *   - 合并设置防止出现"PASS+有意见"或"REJECT+无意见"的不一致状态
     *
     * 跨境电商法务审核的业务意义：
     *   - 不同目标市场（日本、欧美、东南亚）有各自的广告法和商品标示规定
     *   - 某些词语在特定市场涉嫌虚假宣传或违反该地法规（如"最好""最强"在部分国家禁用）
     *   - AI 法务审核并非替代律师，而是第一道自动化筛查，降低人工审核成本
     *
     * @param status PASS 或 REJECT
     * @param comment 审核意见（PASS 时传 null，REJECT 时说明违规原因）
     */
    public void setLegalReviewResult(String status, String comment) {
        this.legalReviewStatus = status;
        this.legalReviewComment = comment;
    }
}
