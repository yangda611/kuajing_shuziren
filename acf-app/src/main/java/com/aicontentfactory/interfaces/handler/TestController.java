package com.aicontentfactory.interfaces.handler;

import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 仅用于测试异常处理的临时 Controller。
 * 不对外提供服务，仅在 dev/test profile 下加载。
 */
@RestController
@Profile({"dev", "test"})
public class TestController {

    @GetMapping("/api/test/biz-exception")
    public void throwBizException() {
        throw new BizException(ErrorCode.USER_NOT_FOUND);
    }

    @GetMapping("/api/test/system-error")
    public void throwSystemError() {
        throw new RuntimeException("测试未捕获异常");
    }
}
