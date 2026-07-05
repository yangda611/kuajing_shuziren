package com.aicontentfactory.domain.membership.model;

import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import static org.assertj.core.api.Assertions.assertThat;

class MembershipTest {

    @Test
    void extend_whenExpired_shouldStartFromNow() {
        Membership m = new Membership(1L, 100L, LocalDateTime.now().minusDays(1), 0);
        m.extend(12);
        assertThat(m.getExpireTime()).isAfter(LocalDateTime.now());
        assertThat(m.getStatus()).isEqualTo(1);
    }

    @Test
    void extend_whenActive_shouldStackOnExpireTime() {
        LocalDateTime future = LocalDateTime.now().plusMonths(6);
        Membership m = new Membership(1L, 100L, future, 1);
        m.extend(12);
        assertThat(m.getExpireTime()).isAfter(future.plusMonths(11));
        assertThat(m.getExpireTime()).isBefore(future.plusMonths(13));
    }

    @Test
    void extend_withPromotion_shouldAddGiftMonths() {
        Membership m = Membership.create(100L);
        m.extend(24); // 12 paid + 12 gift
        assertThat(m.getExpireTime()).isAfter(LocalDateTime.now().plusMonths(23));
        assertThat(m.getStatus()).isEqualTo(1);
    }
}
