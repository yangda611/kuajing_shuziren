package com.aicontentfactory.infrastructure.content.rewrite;

import com.aicontentfactory.domain.content.service.TextGenerationProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Profile("test")
@ConditionalOnProperty(name = "ai.text-generation.default-provider", havingValue = "mock", matchIfMissing = false)
public class MockTextGenerationProvider implements TextGenerationProvider {

    @Override
    public String rewrite(String rawText, String language, String platform) {
        log.info("Mock AI rewrite: language={}, platform={}, textLength={}", language, platform,
                rawText != null ? rawText.length() : 0);
        return "【" + (platform != null ? platform : "AI") + "口播优化结果】" + (rawText != null ? rawText : "");
    }

    @Override
    public String translate(String text, String sourceLanguage, String targetLanguage) {
        log.info("Mock AI translation: source={}, target={}, textLength={}",
                sourceLanguage, targetLanguage, text != null ? text.length() : 0);
        return text != null ? text : "";
    }
}
