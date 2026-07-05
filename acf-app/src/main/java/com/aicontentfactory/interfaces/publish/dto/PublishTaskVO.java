package com.aicontentfactory.interfaces.publish.dto;

import com.aicontentfactory.domain.publish.model.PublishTask;
import lombok.Value;

/**
 * 发布任务视图对象。
 */
@Value(staticConstructor = "of")
public class PublishTaskVO {
    Long id;
    String traceId;
    Long composeWorkId;
    Long publishAccountId;
    String publishTitle;
    String hashtags;
    String publishMode;
    String platformPostId;
    String status;
    String failReason;

    public static PublishTaskVO from(PublishTask task) {
        return PublishTaskVO.of(
                task.getId(),
                task.getTraceId(),
                task.getComposeWorkId(),
                task.getPublishAccountId(),
                task.getPublishTitle(),
                task.getHashtags(),
                task.getPublishMode(),
                task.getPlatformPostId(),
                task.getStatus(),
                task.getFailReason()
        );
    }
}
