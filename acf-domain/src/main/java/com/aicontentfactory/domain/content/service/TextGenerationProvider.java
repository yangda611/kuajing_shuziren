package com.aicontentfactory.domain.content.service;

/**
 * AI 文案改写领域接口。
 * 职责：接收原始文案，返回改写后的目标语言文案。
 */
public interface TextGenerationProvider {

    /**
     * 改写文案。
     *
     * @param rawText   原始文案
     * @param language  目标语言，如 zh/en
     * @return 改写后的文案
     */
    String rewrite(String rawText, String language, String platform);

    /**
     * Translate a spoken script before voice cloning when the user changes the synthesis language.
     *
     * @param text target script in the source language
     * @param sourceLanguage detected source language code
     * @param targetLanguage selected synthesis language code
     * @return translated spoken script
     */
    default String translate(String text, String sourceLanguage, String targetLanguage) {
        return text;
    }
}
