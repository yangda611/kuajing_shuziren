package com.aicontentfactory.common.exception;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BizExceptionTest {

    @Test
    void shouldCarryErrorCode() {
        BizException ex = new BizException(ErrorCode.USER_NOT_FOUND);
        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.USER_NOT_FOUND);
        assertThat(ex.getMessage()).isEqualTo("用户不存在");
    }

    @Test
    void customMessage_shouldOverrideDefault() {
        BizException ex = new BizException(ErrorCode.ORDER_ALREADY_PAID, "订单 NO123 已支付");
        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.ORDER_ALREADY_PAID);
        assertThat(ex.getMessage()).isEqualTo("订单 NO123 已支付");
    }

    @Test
    void shouldBeRuntimeException() {
        assertThat(new BizException(ErrorCode.SYSTEM_ERROR))
                .isInstanceOf(RuntimeException.class);
    }
}
