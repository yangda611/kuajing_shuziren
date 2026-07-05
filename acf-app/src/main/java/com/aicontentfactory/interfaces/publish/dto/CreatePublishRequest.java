package com.aicontentfactory.interfaces.publish.dto;

import lombok.Data;

import java.util.List;

/**
 * 创建发布任务请求。
 */
@Data
public class CreatePublishRequest {
    private Long composeWorkId;
    private String publishTitle;
    private String hashtags;
    private String publishMode;
    private List<Long> platformAccountIds;
}
