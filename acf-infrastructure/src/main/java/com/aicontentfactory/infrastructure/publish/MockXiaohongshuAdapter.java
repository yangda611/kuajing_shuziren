package com.aicontentfactory.infrastructure.publish;

import com.aicontentfactory.common.enums.PlatformType;
import com.aicontentfactory.domain.publish.model.PublishAccount;
import com.aicontentfactory.domain.publish.service.PublishPlatformAdapter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * 小红书发布 Mock 适配器。仅在测试环境使用。
 */
@Slf4j
@Component
@Profile("test")
public class MockXiaohongshuAdapter implements PublishPlatformAdapter {

    @Override
    public PlatformType getPlatformType() {
        return PlatformType.XIAOHONGSHU;
    }

    @Override
    public String publish(PublishAccount account, String videoUrl, String title, String hashtags) {
        String postId = "MOCK_POST_XIAOHONGSHU_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        log.info("Mock 小红书发布: accountId={}, platformAccountId={}, videoUrl={}, title={}, postId={}",
                account.getId(), account.getPlatformAccountId(), videoUrl, title, postId);
        return postId;
    }

    @Override
    public String queryStatus(PublishAccount account, String platformPostId) {
        log.info("Mock 小红书查询状态: accountId={}, platformPostId={}, status=SUCCESS",
                account.getId(), platformPostId);
        return "SUCCESS";
    }
}
