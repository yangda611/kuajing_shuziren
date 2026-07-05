package com.aicontentfactory.domain.avatar.util;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 视频口播内容分段工具。
 *
 * 作用：将长文本按视频时长限制切分为多个段落，每段对应一个 Veo 生成的短视频。
 * 为什么要分段？
 *   - Veo 3.1 单次生成固定时长 8 秒（1080p 竖屏）
 *   - 中文口播语速约 6-7 字/秒 → 8 秒 ≈ 48-56 字
 *   - 如果文案超过 50 字，直接丢给 Veo 会丢失大部分内容
 *   - 分段后每段独立生成视频，合成时按顺序拼接为完整视频
 *
 * 分段策略：
 *   1. 优先按句号/问号/感叹号等句末标点切分（语义完整）
 *   2. 如果单句超过最大字数，在逗号处切分
 *   3. 兜底按固定字数截断
 *
 * 字数估算：中文口语朗读约 6.5 字/秒，8 秒上限取整为 50 字/段。
 */
public class ContentSegmentUtil {

    /** 每秒中文字数（口语朗读） */
    private static final double CHARS_PER_SECOND = 6.5;
    /** Veo 3.1 1080p 单段最大时长（秒） */
    private static final int MAX_DURATION_SECONDS = 8;
    /** 每段最大中文字数 = 6.5 * 8 ≈ 52，向下取整 50 */
    public static final int MAX_CHARS_PER_SEGMENT = 50;

    /**
     * 将文本按视频时长限制切分为多个段落。
     *
     * @param text 完整文案
     * @return 分段列表，每段 ≤ 50 字。空文本返回空列表。
     */
    public static List<String> segment(String text) {
        List<String> segments = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return segments;
        }

        String remaining = text.trim();
        while (!remaining.isEmpty()) {
            if (remaining.length() <= MAX_CHARS_PER_SEGMENT) {
                segments.add(remaining);
                break;
            }

            // 在 MAX_CHARS_PER_SEGMENT 范围内找最佳断点
            int cutPoint = findBestCutPoint(remaining, MAX_CHARS_PER_SEGMENT);
            segments.add(remaining.substring(0, cutPoint).trim());
            remaining = remaining.substring(cutPoint).trim();
        }

        return segments;
    }

    /**
     * 在目标位置附近寻找最佳切分点。
     *
     * 优先级：
     *   1. 句末标点后切分（。！？；\n）
     *   2. 逗号/顿号后切分（，、）
     *   3. 兜底在目标字数处硬切分
     */
    private static int findBestCutPoint(String text, int targetLength) {
        // 只在 targetLength 前后 20 个字符范围内搜索
        int searchStart = Math.max(targetLength - 20, 10);
        int searchEnd = Math.min(targetLength + 20, text.length() - 1);

        // 第一优先级：找句末标点
        Matcher sentenceEnd = Pattern.compile("[。！？；\\n]").matcher(text);
        int bestCut = -1;
        while (sentenceEnd.find(searchStart)) {
            int pos = sentenceEnd.end();
            if (pos <= searchEnd) {
                bestCut = pos;
            } else {
                break;
            }
        }
        if (bestCut > 0) return bestCut;

        // 第二优先级：找逗号/顿号
        Matcher comma = Pattern.compile("[，、]").matcher(text);
        bestCut = -1;
        while (comma.find(searchStart)) {
            int pos = comma.end();
            if (pos <= searchEnd) {
                bestCut = pos;
            } else {
                break;
            }
        }
        if (bestCut > 0) return bestCut;

        // 兜底：在 targetLength 处硬切
        return targetLength;
    }
}
