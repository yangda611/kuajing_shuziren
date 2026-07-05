package com.aicontentfactory.infrastructure.config;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

@Component
public class PromptTemplateService implements InitializingBean {

    private final Properties prompts = new Properties();

    @Override
    public void afterPropertiesSet() throws Exception {
        ClassPathResource resource = new ClassPathResource("prompts.properties");
        try (InputStream inputStream = resource.getInputStream();
             InputStreamReader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8)) {
            prompts.load(reader);
        }
    }

    public String render(String key, Object... args) {
        String template = prompts.getProperty(key);
        if (template == null) {
            throw new IllegalArgumentException("Prompt template not found: " + key);
        }
        return args == null || args.length == 0 ? template : String.format(template, args);
    }
}
