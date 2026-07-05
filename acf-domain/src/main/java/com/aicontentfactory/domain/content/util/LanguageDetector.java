package com.aicontentfactory.domain.content.util;

import java.util.Locale;
import java.util.Map;

/**
 * Lightweight script-based language detection for choosing the default speech language.
 */
public final class LanguageDetector {

    private static final Map<String, String> LABELS = Map.ofEntries(
            Map.entry("zh", "Chinese"),
            Map.entry("en", "English"),
            Map.entry("ja", "Japanese"),
            Map.entry("ko", "Korean"),
            Map.entry("es", "Spanish"),
            Map.entry("fr", "French"),
            Map.entry("de", "German"),
            Map.entry("pt", "Portuguese"),
            Map.entry("it", "Italian"),
            Map.entry("ru", "Russian"),
            Map.entry("ar", "Arabic"),
            Map.entry("th", "Thai"),
            Map.entry("vi", "Vietnamese"),
            Map.entry("id", "Indonesian"),
            Map.entry("ms", "Malay")
    );

    private LanguageDetector() {
    }

    public static String detect(String text, String fallback) {
        if (text == null || text.isBlank()) {
            return normalize(fallback);
        }

        int cjk = 0;
        int kana = 0;
        int hangul = 0;
        int cyrillic = 0;
        int arabic = 0;
        int thai = 0;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            Character.UnicodeBlock block = Character.UnicodeBlock.of(ch);
            if (block == Character.UnicodeBlock.HIRAGANA || block == Character.UnicodeBlock.KATAKANA) {
                kana++;
            } else if (block == Character.UnicodeBlock.HANGUL_SYLLABLES
                    || block == Character.UnicodeBlock.HANGUL_JAMO
                    || block == Character.UnicodeBlock.HANGUL_COMPATIBILITY_JAMO) {
                hangul++;
            } else if (block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS
                    || block == Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS) {
                cjk++;
            } else if (block == Character.UnicodeBlock.CYRILLIC) {
                cyrillic++;
            } else if (block == Character.UnicodeBlock.ARABIC) {
                arabic++;
            } else if (block == Character.UnicodeBlock.THAI) {
                thai++;
            }
        }

        if (kana > 0) {
            return "ja";
        }
        if (hangul > 0) {
            return "ko";
        }
        if (cjk > 0) {
            return "zh";
        }
        if (cyrillic > 0) {
            return "ru";
        }
        if (arabic > 0) {
            return "ar";
        }
        if (thai > 0) {
            return "th";
        }

        String lower = text.toLowerCase(Locale.ROOT);
        if (containsAny(lower, "¿", "¡", "ñ", " que ", " para ", " con ", " una ", " los ", " las ")) {
            return "es";
        }
        if (containsAny(lower, "ç", "œ", " avec ", " pour ", " une ", " les ", " des ", " est ")) {
            return "fr";
        }
        if (containsAny(lower, "ã", "õ", " você ", " para ", " uma ", " dos ", " das ")) {
            return "pt";
        }
        if (containsAny(lower, " und ", " der ", " die ", " das ", " nicht ", " ist ")) {
            return "de";
        }
        if (containsAny(lower, " il ", " lo ", " la ", " che ", " per ", " una ", " non ")) {
            return "it";
        }
        if (containsAny(lower, " và ", " của ", " là ", " không ", " một ")) {
            return "vi";
        }
        if (containsAny(lower, " yang ", " untuk ", " dengan ", " tidak ", " saya ")) {
            return "id";
        }
        return "en";
    }

    public static String label(String language) {
        return LABELS.getOrDefault(normalize(language), normalize(language));
    }

    private static String normalize(String language) {
        if (language == null || language.isBlank()) {
            return "zh";
        }
        String value = language.trim().toLowerCase(Locale.ROOT);
        int separator = value.indexOf('-');
        if (separator > 0) {
            value = value.substring(0, separator);
        }
        return value;
    }

    private static boolean containsAny(String text, String... tokens) {
        for (String token : tokens) {
            if (text.contains(token)) {
                return true;
            }
        }
        return false;
    }
}
