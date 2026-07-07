package com.aicontentfactory.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "r2.storage")
public class R2StorageProperties {
    private String endpoint;
    private String publicBaseUrl;
    private String bucket;
    private String accessKeyId;
    private String secretAccessKey;
    private Integer presignMinutes = 60;
}
