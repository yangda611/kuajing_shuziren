package com.aicontentfactory.domain.voice.service;

/**
 * Voice clone and speech synthesis provider.
 */
public interface VoiceCloneProvider {

    /**
     * Keep profile creation lightweight. Providers with a real pre-clone step may override this.
     *
     * @param audioUrl source audio material URL
     * @return provider reference. One-shot providers return the source audio URL itself.
     */
    default String cloneVoice(String audioUrl) {
        return audioUrl;
    }

    /**
     * Generate a speech file from the user's source audio and the target script.
     *
     * @param sourceAudioUrl source audio material URL
     * @param text target script
     * @param emotion emotion type
     * @param speed speech speed
     * @param language target language
     * @return generated audio file URL
     */
    String synthesize(String sourceAudioUrl, String text, String emotion, double speed, String language);
}
