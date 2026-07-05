package com.aicontentfactory.infrastructure.voice;

import com.aicontentfactory.domain.voice.service.VoiceCloneProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Mock voice generation provider.
 */
@Slf4j
@Component
@Profile("test")
@ConditionalOnProperty(name = "ai.voice-clone.default-provider", havingValue = "mock", matchIfMissing = false)
public class MockVoiceCloneProvider implements VoiceCloneProvider {

    @Override
    public String synthesize(String sourceAudioUrl, String text, String emotion, double speed, String language) {
        String mockAudioUrl = "https://mock-audio.local/voice/" + UUID.randomUUID() + ".mp3";
        log.info("Mock voice synthesis: sourceAudioUrl={}, emotion={}, speed={}, language={}, textLength={}, audioUrl={}",
                sourceAudioUrl, emotion, speed, language, text != null ? text.length() : 0, mockAudioUrl);
        return mockAudioUrl;
    }
}
