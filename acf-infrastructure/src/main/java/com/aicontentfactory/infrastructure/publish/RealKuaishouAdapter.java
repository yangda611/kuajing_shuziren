package com.aicontentfactory.infrastructure.publish;

import com.aicontentfactory.common.enums.PlatformType;
import com.aicontentfactory.domain.publish.model.PublishAccount;
import com.aicontentfactory.domain.publish.service.PublishPlatformAdapter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 快手平台浏览器自动化发布适配器。
 * 使用 Playwright headless Chromium 模拟用户在浏览器中登录快手创作者中心并发布视频。
 */
@Slf4j
@Component
@Profile("!test")
@RequiredArgsConstructor
public class RealKuaishouAdapter implements PublishPlatformAdapter {

    private final BrowserAutomationPublisher browserAutomationPublisher;

    @Override
    public PlatformType getPlatformType() {
        return PlatformType.KUAISHOU;
    }

    @Override
    public String publish(PublishAccount account, String videoUrl, String title, String hashtags) {
        log.info("RealKuaishouAdapter publishing: accountId={}, platformAccountId={}, title={}",
                account.getId(), account.getPlatformAccountId(), title);

        String postId = browserAutomationPublisher.publish(
                PlatformType.KUAISHOU,
                account.getCookiesJson(),
                videoUrl,
                title,
                hashtags
        );
        log.info("RealKuaishouAdapter result: postId={}", postId);
        return postId;
    }

    @Override
    public String queryStatus(PublishAccount account, String platformPostId) {
        log.info("RealKuaishouAdapter queryStatus: accountId={}, platformPostId={}",
                account.getId(), platformPostId);
        return browserAutomationPublisher.queryStatus(
                PlatformType.KUAISHOU,
                account.getCookiesJson(),
                platformPostId
        );
    }
}
