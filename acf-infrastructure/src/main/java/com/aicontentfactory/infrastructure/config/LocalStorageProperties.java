package com.aicontentfactory.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Local material storage configuration.
 */
@Data
@Component
@ConfigurationProperties(prefix = "local.storage")
public class LocalStorageProperties {
    private String basePath;
    private String urlPrefix;
}
