package com.aicontentfactory.domain.content.service;

/**
 * 视频解析领域接口。
 * 职责：从视频链接中提取文案原文。
 */
public interface VideoParseProvider {

    /**
     * 视频解析结果。
     */
    record VideoParseResult(String text, String language, String title, String author) {
        public VideoParseResult(String text, String language) {
            this(text, language, null, null);
        }
    }

    /**
     * 解析视频，提取文案文本。
     *
     * @param videoUrl 视频链接
     * @return 提取出的文案文本
     */
    VideoParseResult parse(String videoUrl);
}
