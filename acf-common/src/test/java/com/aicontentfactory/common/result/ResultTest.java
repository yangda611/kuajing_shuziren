package com.aicontentfactory.common.result;

import com.aicontentfactory.common.exception.ErrorCode;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ResultTest {

    @Test
    void ok_shouldReturnSuccessCode() {
        Result<Void> result = Result.ok();
        assertThat(result.getCode()).isZero();
        assertThat(result.getMessage()).isEqualTo("ok");
        assertThat(result.getData()).isNull();
    }

    @Test
    void ok_withData_shouldContainData() {
        String data = "test";
        Result<String> result = Result.ok(data);
        assertThat(result.getCode()).isZero();
        assertThat(result.getData()).isEqualTo("test");
    }

    @Test
    void fail_withErrorCode_shouldUseEnumValues() {
        Result<Void> result = Result.fail(ErrorCode.USER_NOT_FOUND);
        assertThat(result.getCode()).isEqualTo(10001);
        assertThat(result.getMessage()).isEqualTo("用户不存在");
    }

    @Test
    void fail_withCustomMessage_shouldOverrideDefault() {
        Result<Void> result = Result.fail(ErrorCode.USER_NOT_FOUND, "用户 xxx 不存在");
        assertThat(result.getCode()).isEqualTo(10001);
        assertThat(result.getMessage()).isEqualTo("用户 xxx 不存在");
    }

    @Test
    void pageResult_shouldContainAllFields() {
        List<String> list = Arrays.asList("a", "b", "c");
        PageResult<String> page = new PageResult<>(100, 1, 10, list);
        assertThat(page.getCode()).isZero();
        assertThat(page.getTotal()).isEqualTo(100);
        assertThat(page.getPageNo()).isEqualTo(1);
        assertThat(page.getPageSize()).isEqualTo(10);
        assertThat(page.getData()).hasSize(3);
    }
}
