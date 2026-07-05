package com.aicontentfactory;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * AI 短视频内容自动化平台主启动类。
 * 扫描路径 com.aicontentfactory 覆盖所有模块的 Spring Bean。
 */
@SpringBootApplication(scanBasePackages = "com.aicontentfactory")
@MapperScan("com.aicontentfactory.infrastructure")
public class AcfApplication {

    public static void main(String[] args) {
        SpringApplication.run(AcfApplication.class, args);
    }
}
