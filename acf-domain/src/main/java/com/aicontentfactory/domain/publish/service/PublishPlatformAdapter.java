package com.aicontentfactory.domain.publish.service;

import com.aicontentfactory.common.enums.PlatformType;
import com.aicontentfactory.domain.publish.model.PublishAccount;

public interface PublishPlatformAdapter {
    PlatformType getPlatformType();

    String publish(PublishAccount account, String videoUrl, String title, String hashtags);

    String queryStatus(PublishAccount account, String platformPostId);
}
