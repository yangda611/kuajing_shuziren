package com.aicontentfactory.infrastructure.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class JwtUtilTest {

    private JwtUtil jwtUtil;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil("test-secret-key-that-is-at-least-256-bits-long-for-hs256");
    }

    @Test
    void generatedToken_shouldBeValid() {
        String token = jwtUtil.generate(1L, "13800138000");
        assertThat(jwtUtil.validate(token)).isTrue();
    }

    @Test
    void shouldExtractUserId() {
        String token = jwtUtil.generate(42L, "13900139000");
        assertThat(jwtUtil.getUserIdFromToken(token)).isEqualTo(42L);
    }

    @Test
    void shouldExtractPhone() {
        String token = jwtUtil.generate(1L, "13800138000");
        assertThat(jwtUtil.getPhoneFromToken(token)).isEqualTo("13800138000");
    }

    @Test
    void invalidToken_shouldNotValidate() {
        assertThat(jwtUtil.validate("invalid.token.here")).isFalse();
    }

    @Test
    void tokenWithWrongSecret_shouldNotValidate() {
        String token = jwtUtil.generate(1L, "13800138000");
        JwtUtil otherUtil = new JwtUtil("different-secret-key-that-is-also-long-enough");
        assertThat(otherUtil.validate(token)).isFalse();
    }
}
