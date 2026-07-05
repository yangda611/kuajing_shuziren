package com.aicontentfactory.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * AI 服务商配置属性 —— 从 application.yml 的 ai.* 段读取。
 *
 * YAML 结构对应关系：
 *   ai:
 *     text-generation:          → ProviderCategory
 *       default-provider: agnes → ProviderCategory.defaultProvider
 *       providers:              → ProviderCategory.providers (Map)
 *         agnes:                → ProviderConfig (value of providers["agnes"])
 *           model-id: agnes-2.0-flash
 *           api-key: sk-xxx
 *           endpoint: https://...
 *
 * 为什么每类 AI 能力独立一个 ProviderCategory？
 *   - 文本生成、语音克隆、数字人生成、法务审核、视频解析五类能力
 *     可能需要不同的 AI 供应商，互不干扰
 *   - 例如：文本生成用 Agnes AI，语音克隆用其他专业服务商
 *   - 独立配置使得切换某个能力的供应商不影响其他能力
 *
 * 为什么不用嵌套 Map（Map<String, Map<String, Map<String, String>>>）？
 *   - Spring Boot 的 @ConfigurationProperties relaxed binding 对三层及以上
 *     嵌套 Map 支持不稳定（属性名中可能包含点号，解析歧义）
 *   - 扁平化为两层：ProviderCategory.providers (Map<String, ProviderConfig>)
 *     每个 ProviderConfig 是简单的三个字段（modelId, apiKey, endpoint）
 *
 * defaultProvider 的作用：
 *   - 指向当前生效的供应商名称（key of the providers map）
 *   - 切换供应商只需改这一个值：agnes → dify，不需要改代码
 *   - 如果 defaultProvider 在 providers map 中不存在，
 *     getActive() 返回 null → 业务代码应做防御性检查
 */
@Data
@Component
@ConfigurationProperties(prefix = "ai")
public class AiProviderProperties {

    /** 文本生成（AI 文案改写、内容生成） */
    private ProviderCategory textGeneration = new ProviderCategory();
    /** 语音克隆（声音克隆和合成） */
    private ProviderCategory voiceClone = new ProviderCategory();
    /** 数字人生成（虚拟形象生成） */
    private ProviderCategory avatarGeneration = new ProviderCategory();
    /** 法务审核（跨境合规检查） */
    private ProviderCategory legalReview = new ProviderCategory();
    /** 视频解析（从视频中提取文案） */
    private ProviderCategory videoParse = new ProviderCategory();

    /**
     * 单类 AI 能力配置：当前生效的供应商 + 多个备选供应商。
     *
     * YAML 对应示例：
     *   text-generation:
 *     default-provider: agnes
 *     providers:
 *       agnes:
 *         model-id: agnes-2.0-flash
 *         api-key: ${AGNES_API_KEY}
 *         endpoint: https://apihub.agnes-ai.com/v1/chat/completions
     */
    @Data
    public static class ProviderCategory {
        /**
         * 当前生效的供应商名称（对应 providers map 中的一个 key）。
         * 不提供代码层默认值；缺少配置时由具体 provider fail fast。
         */
        /** yaml: default-provider */
        private String defaultProvider;
        /**
         * 所有可供选择的供应商配置。
         * key = 供应商名称（如 agnes, dify, veo），value = 该供应商的 API 配置。
         */
        /** yaml: providers */
        private Map<String, ProviderConfig> providers = new HashMap<>();

        /**
         * 获取当前生效的供应商配置。
         *
         * 为什么可能返回 null？
         *   - 如果 defaultProvider 值在 providers map 中不存在
         *   - 调用方应做非空检查并 fail fast
         *
         * @return 当前激活的 ProviderConfig，或 null
         */
        public ProviderConfig getActive() {
            return providers.get(defaultProvider);
        }
    }

    /**
     * 单个 AI 服务商配置。
     *
     * YAML 对应示例：
     *   agnes:
     *     model-id: agnes-2.0-flash     → 模型标识（API 调用时传给 AI 服务商）
     *     api-key: sk-xxx               → API 密钥（通过环境变量注入，不写死）
     *     endpoint: https://...         → API 端点地址（OpenAI 兼容模式）
     *
     * 为什么这三个字段是必需的？
     *   - modelId：不同服务商的模型标识规则不同（agnes-2.0-flash 等）
     *   - apiKey：每个服务商独立的认证密钥
     *   - endpoint：支持 OpenAI 兼容 API 模式的服务商使用同一端点格式
     *     非 OpenAI 兼容的端点需要 Adapter 层额外适配
     */
    @Data
    public static class ProviderConfig {
        /** yaml: model-id — 模型标识，如 agnes-2.0-flash */
        private String modelId;
        /** yaml: api-key — API 密钥，从环境变量注入 */
        private String apiKey;
        /** yaml: endpoint — API 端点 URL，OpenAI 兼容模式 */
        private String endpoint;
    }
}
