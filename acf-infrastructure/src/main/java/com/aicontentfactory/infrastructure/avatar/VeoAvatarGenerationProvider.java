package com.aicontentfactory.infrastructure.avatar;

import com.aicontentfactory.domain.avatar.service.AvatarGenerationProvider;
import com.aicontentfactory.infrastructure.config.AiProviderProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

/**
 * Veo 3.1 数字人口播视频生成 Provider（OpenAI 兼容 API 格式）。
 *
 * 调用第三方 API 代理（如 openclawroot.com）的 Veo 3.1 模型，根据文字提示词生成短视频。
 * 当 ai.avatar-generation.default-provider=veo 时自动激活。
 *
 * Veo 3.1 1080p Portrait 特点：
 *   - 竖屏尺寸 1080x1920，适合抖音/快手/视频号
 *   - 人物居中，正面面对镜头
 *   - 支持自然语言提示词控制场景、光线、风格
 *   - 通过 OpenAI 兼容 API 接口调用
 *
 * API 请求格式（OpenAI 兼容）：
 *   POST {endpoint}/v1/chat/completions
 *   Authorization: Bearer {api-key}
 *   {
 *     "model": "veo3.1-1080p-portrait",
 *     "messages": [
 *       {"role": "system", "content": "你是视频生成助手..."},
 *       {"role": "user", "content": "场景描述提示词..."}
 *     ]
 *   }
 *
 * 如果代理使用的是 /v1/images/generations 端点（DALL-E 兼容），
 * 则将请求类型改为 images/generations，格式参照 DALL-E API。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "ai.avatar-generation.default-provider", havingValue = "veo", matchIfMissing = false)
public class VeoAvatarGenerationProvider implements AvatarGenerationProvider {

    private final AiProviderProperties.ProviderConfig config;
    private final RestTemplate restTemplate;

    public VeoAvatarGenerationProvider(AiProviderProperties properties) {
        this.config = properties.getAvatarGeneration().getActive();
        this.restTemplate = new RestTemplate();
        log.info("Veo AvatarGeneration 已激活: model={}, endpoint={}",
                config != null ? config.getModelId() : "missing",
                config != null ? config.getEndpoint() : "missing");
    }

    /**
     * 生成数字人口播视频。
     *
     * 为什么只生成 1 段而不是分段？
     *   - Veo 每次调用独立生成，无法保证画面连续性（人物姿态、光线、角度可能不同）
     *   - 多段硬拼接会出现明显跳帧，用户体验差
     *   - 1 段高质量 8 秒循环视频 + 配音 + 字幕，反而比多段拼接更自然
     *
     * 长文本处理：在 Compose 合成阶段，将此 8 秒视频无缝循环播放，
     * 叠加 TTS 配音和字幕轨道。实际抖音/快手等平台的数字人口播视频也是这么做的。
     *
     * @param avatarProfileId 形象档案 ID（用作角色设定选择）
     * @param audioUrl 配音音频地址（Veo 不使用音频，仅用于日志）
     * @param text 口播文案文本（仅用于日志）
     * @return 8 秒循环用视频 URL
     */
    @Override
    public String generateAvatar(String avatarProfileId, String audioUrl, String text) {
        validateConfig();
        long textLength = text != null ? text.length() : 0;
        log.info("Veo 单段视频生成: textLen={}, audioUrl={}", textLength, audioUrl);

        String prompt = buildCinematicPrompt(avatarProfileId);
        String videoUrl = requestVideoGeneration(prompt);

        log.info("Veo 视频生成完成 (Compose阶段将循环播放): videoUrl={}", videoUrl);
        return videoUrl;
    }

    /**
     * 构建电影级提示词，控制 Veo 生成高质量口播视频。
     *
     * 提示词结构（按 Veo 最佳实践排序）：
     *   1. 人物设定 —— 外貌、着装、位置
     *   2. 动作和表情 —— "正面面对镜头，自然微笑"
     *   3. 拍摄风格 —— 镜头焦距、景深
     *   4. 光线方案 —— 主光、辅光、色调
     *   5. 运镜方式 —— 固定机位、人物居中
     *   6. 限制条件 —— 无文字/水印/Logo
     */
    private String buildCinematicPrompt(String avatarProfileId) {
        String characterDesc = switch (avatarProfileId != null ? avatarProfileId.toLowerCase() : "default") {
            case "business", "1" ->
                    "一位专业的商务人士，穿着深蓝色修身西装，站在现代化高层办公室的落地窗前，窗外是城市天际线";
            case "teacher", "2" ->
                    "一位亲切的女教师，戴着精致眼镜，穿着知性衬衫，站在明亮整洁的教室黑板前";
            case "host", "3" ->
                    "一位活力四射的年轻主持人，穿着时尚休闲装，站在专业摄影棚内，背后是品牌背景墙";
            case "doctor", "4" ->
                    "一位穿着白大褂的医生，坐在整洁有序的诊室里，窗外自然光柔和射入，桌上摆放着医疗器械";
            default ->
                    "一位自信从容的演讲者，穿着得体商务装，面对镜头，背景简洁专业，色彩柔和";
        };

        return String.format("""
                %s，正面面对镜头，表情自然，眼神专注，嘴唇微动做说话状态。
                拍摄风格：电影级画质，85mm 大光圈镜头，浅景深，背景适度虚化，人物与背景分离明显。
                光线设计：正面柔和的环形补光灯做主光，侧面窗户自然光做辅光，呈现温暖专业的立体感，面部光影层次分明。
                色彩调性：暖色调，色彩饱和度适中偏暖，肤色自然白皙，画面整体氛围高端舒适。
                运镜：稳定固定机位，人物居中偏上三分法构图，视线正对镜头，有呼吸感的微妙身体晃动。
                画面中不要出现任何文字、滚动字幕、水印、Logo、图标或 AI 生成痕迹。
                整体风格：高端品牌商业口播短视频，TikTok/抖音/视频号竖屏格式，适合跨境电商产品介绍。""", characterDesc);
    }

    /**
     * 向 API 发送视频生成请求（OpenAI 兼容格式）。
     *
     * 默认使用 /v1/chat/completions 端点。
     * 如果代理需要 DALL-E 兼容的 /v1/images/generations 格式，
     * 会尝试自动降级。
     */
    private String requestVideoGeneration(String prompt) {
        // ===== 方式1: Chat Completions 格式 =====
        Map<String, Object> body = Map.of(
                "model", config.getModelId(),
                "messages", List.of(
                        Map.of("role", "system", "content",
                                "你是一个专业的视频生成模型。根据用户描述的完整场景、人物、光线、运镜、风格，生成一段高清竖屏短视频。直接返回生成的视频。" ),
                        Map.of("role", "user", "content", prompt)
                ),
                "max_tokens", 4096,
                "temperature", 0.8
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + config.getApiKey());

        String url = config.getEndpoint() + "/v1/chat/completions";
        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

        try {
            log.info("Veo 提交生成请求: model={}, promptLength={}, url={}",
                    config.getModelId(), prompt.length(), url);

            ResponseEntity<Map> response = restTemplate.postForEntity(url, request, Map.class);
            return extractVideoUrl(response.getBody());

        } catch (Exception e1) {
            log.warn("Chat Completions 格式调用失败, 尝试 Images Generations 格式: {}", e1.getMessage());
            return requestVideoGenerationViaImagesApi(prompt);
        }
    }

    /**
     * 降级方案: DALL-E 兼容 /v1/images/generations 格式。
     * 部分代理可能使用此端点来生成视频。
     */
    private String requestVideoGenerationViaImagesApi(String prompt) {
        Map<String, Object> body = Map.of(
                "model", config.getModelId(),
                "prompt", prompt,
                "n", 1,
                "size", "1080x1920",
                "response_format", "url"
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + config.getApiKey());

        String url = config.getEndpoint() + "/v1/images/generations";
        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

        try {
            log.info("Veo 提交 Images API 请求: model={}", config.getModelId());
            ResponseEntity<Map> response = restTemplate.postForEntity(url, request, Map.class);
            return extractVideoUrlFromImages(response.getBody());
        } catch (Exception e) {
            log.error("Veo Images API 也失败: {}", e.getMessage(), e);
            throw new RuntimeException("Veo 视频生成服务暂时不可用，请检查 API Key 和网络连接", e);
        }
    }

    /**
     * 从 Chat Completions 响应中提取视频 URL。
     * 支持的响应格式：
     *   - OpenAI 标准: choices[0].message.content（内容可能是 URL 或含 URL 的文本）
     *   - 直接返回: data[0].url
     */
    private String extractVideoUrl(Map<String, Object> body) {
        if (body == null) {
            throw new RuntimeException("API 返回空响应");
        }

        // 1. 尝试从 choices[0].message.content 提取
        try {
            List<Map<String, Object>> choices = (List<Map<String, Object>>) body.get("choices");
            if (choices != null && !choices.isEmpty()) {
                Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
                String content = (String) message.get("content");
                if (content != null) {
                    // content 可能直接是 URL，或包含 URL 的文本
                    String url = extractUrlFromText(content);
                    if (url != null) return url;
                    // 如果没提取到 URL，返回原始 content（可能是相对路径）
                    log.warn("响应 content 中未找到 URL，返回原始内容: {}", content.substring(0, Math.min(100, content.length())));
                    return content.trim();
                }
            }
        } catch (Exception e) {
            log.debug("不是 standard chat response 格式, 尝试其他格式: {}", e.getMessage());
        }

        // 2. 尝试从 data[0].url 提取
        try {
            List<Map<String, Object>> dataList = (List<Map<String, Object>>) body.get("data");
            if (dataList != null && !dataList.isEmpty()) {
                String url = (String) dataList.get(0).get("url");
                if (url != null) return url;
            }
        } catch (Exception e) {
            log.debug("不是 data[0].url 格式: {}", e.getMessage());
        }

        // 3. 最后尝试直接获取 url 字段
        Object url = body.get("url");
        if (url instanceof String s && !s.isBlank()) return s;

        log.error("无法从响应中提取视频 URL, 响应keys: {}", body.keySet());
        throw new RuntimeException("无法从 Veo 响应中提取视频 URL");
    }

    /**
     * 从 Images API 响应中提取视频 URL。
     */
    private String extractVideoUrlFromImages(Map<String, Object> body) {
        if (body == null) {
            throw new RuntimeException("Images API 返回空响应");
        }
        try {
            List<Map<String, Object>> dataList = (List<Map<String, Object>>) body.get("data");
            if (dataList != null && !dataList.isEmpty()) {
                String url = (String) dataList.get(0).get("url");
                if (url != null) return url;
            }
        } catch (Exception e) {
            log.error("Images API 响应解析失败: {}", e.getMessage());
        }
        throw new RuntimeException("无法从 Images API 响应中提取视频 URL");
    }

    /**
     * 从文本中提取第一个 https URL。
     */
    private String extractUrlFromText(String text) {
        if (text == null) return null;
        // 匹配 https:// 开头的 URL
        int httpsIdx = text.indexOf("https://");
        if (httpsIdx >= 0) {
            int endIdx = text.indexOf(" ", httpsIdx);
            if (endIdx < 0) endIdx = text.indexOf("\n", httpsIdx);
            if (endIdx < 0) endIdx = text.length();
            return text.substring(httpsIdx, endIdx).trim();
        }
        return null;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private void validateConfig() {
        if (config == null || isBlank(config.getModelId()) || isBlank(config.getApiKey()) || isBlank(config.getEndpoint())) {
            throw new IllegalStateException("Veo avatar generation provider config is missing");
        }
    }
}
