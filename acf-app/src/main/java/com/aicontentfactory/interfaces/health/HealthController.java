package com.aicontentfactory.interfaces.health;

import com.aicontentfactory.common.result.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 健康检查接口。
 * 用于容器存活探针和负载均衡健康检查。
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    @GetMapping("/health")
    public Result<Void> health() {
        return Result.ok();
    }
}
