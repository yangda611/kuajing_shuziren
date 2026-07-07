package com.aicontentfactory.domain.avatar.service;

/**
 * 数字人视频生成领域接口。
 * 职责：根据形象档案和音频生成口播视频。
 */
/**
 * 数字人视频生成领域接口。
 * 职责：根据形象档案和配音音频生成口播视频。
 *
 * 为什么需要 text 参数？
 *   - 文本长度决定了视频时长：中文口播约 6.5 字/秒
 *   - Veo 单次只能生成 4-8 秒视频 → 约 50 字上限
 *   - 长文本需要分段生成多个短视频
 *   - 提供 text 让 Provider 内部做分段判断和批量生成
 */
public interface AvatarGenerationProvider {

    /**
     * 生成数字人口播视频。
     *
     * @param avatarProfileId 数字人形象档案ID
     * @param audioUrl 配音音频地址
     * @param text 口播文案文本（用于判断视频时长和分段生成）
     * @return 生成的视频 URL。如果 text 超过 50 字，可能返回多段视频 URL（逗号分隔）
     */
    String generateAvatar(String avatarProfileId, String audioUrl, String text);

    default String generateAvatarFromTemplate(String videoUrl, String audioUrl, String refImageUrl, String text) {
        return generateAvatar(videoUrl, audioUrl, text);
    }
}
