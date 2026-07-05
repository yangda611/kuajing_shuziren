package com.aicontentfactory.domain.content.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LanguageDetectorTest {

    @Test
    void detectsCommonScriptLanguages() {
        assertEquals("zh", LanguageDetector.detect("高级感口播很难？按照这个顺序来。", "en"));
        assertEquals("ja", LanguageDetector.detect("これはテストです", "zh"));
        assertEquals("ko", LanguageDetector.detect("안녕하세요 테스트입니다", "zh"));
        assertEquals("en", LanguageDetector.detect("This is a spoken script for a product video.", "zh"));
    }

    @Test
    void fallsBackWhenTextIsEmpty() {
        assertEquals("fr", LanguageDetector.detect(" ", "fr-FR"));
    }
}
