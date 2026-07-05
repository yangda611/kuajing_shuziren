package com.aicontentfactory.infrastructure.publish;

import com.aicontentfactory.common.enums.PlatformType;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.playwright.*;
import com.microsoft.playwright.options.Cookie;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.SameSiteAttribute;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 浏览器自动化发布器。
 * 使用 Playwright headless Chromium 模拟用户在浏览器中登录并发布视频。
 * 不调用平台 API（大多数中文平台没有公开的发布 API），而是直接操作 DOM。
 */
@Slf4j
@Service
public class BrowserAutomationPublisher {

    private final ObjectMapper objectMapper;
    private final boolean headless;

    private Playwright playwright;
    private Browser browser;

    public BrowserAutomationPublisher(ObjectMapper objectMapper,
                                      @Value("${publish.browser.headless:true}") boolean headless) {
        this.objectMapper = objectMapper;
        this.headless = headless;
    }

    /**
     * 用浏览器自动化发布视频到指定平台。
     *
     * @param platform    平台类型
     * @param cookiesJson 用户导入的 cookie JSON 数组字符串
     * @param videoPath   本地视频文件路径（绝对路径）
     * @param title       发布标题
     * @param hashtags    话题标签
     * @return 发布后的平台内容 ID
     */
    public String publish(PlatformType platform, String cookiesJson, String videoPath,
                          String title, String hashtags) {
        if (cookiesJson == null || cookiesJson.isBlank()) {
            throw new IllegalStateException("Platform " + platform.getCode() + " has no cookies configured");
        }

        PlatformPublishConfig config = PlatformPublishConfig.forPlatform(platform);
        BrowserContext context = null;

        try {
            ensureBrowser();

            // 解析 cookie JSON 为 Playwright Cookie 列表
            List<Cookie> cookies = parseCookies(cookiesJson);

            context = browser.newContext(new Browser.NewContextOptions()
                    .setViewportSize(1920, 1080));
            context.setDefaultTimeout(60000);

            context.addCookies(cookies);

            Page page = context.newPage();
            String resultPostId = null;

            try {
                // 1. 导航到发布页
                log.info("Navigating to publish page for {}: {}", platform.getCode(), config.getPublishUrl());
                page.navigate(config.getPublishUrl(), new Page.NavigateOptions().setTimeout(60000));

                // 2. 等待页面加载，检查是否需要登录
                page.waitForLoadState(LoadState.NETWORKIDLE,
                        new Page.WaitForLoadStateOptions().setTimeout(30000));

                // 检查是否登录成功
                String currentUrl = page.url();
                log.info("{} current URL after navigation: {}", platform.getCode(), currentUrl);

                if (isLoginPage(platform, currentUrl)) {
                    throw new IllegalStateException("Cookies expired or invalid for "
                            + platform.getCode() + ", current URL: " + currentUrl);
                }

                // 3. 上传视频文件
                log.info("Uploading video file for {}: {}", platform.getCode(), videoPath);
                Path videoFilePath = Paths.get(videoPath);
                if (videoFilePath.toFile().exists()) {
                    page.locator(config.getFileInputSelector()).first()
                            .setInputFiles(new Path[]{videoFilePath},
                                    new Locator.SetInputFilesOptions().setTimeout(300000));
                    log.info("Video file selected for {}", platform.getCode());
                } else {
                    throw new IllegalStateException("Video file not found: " + videoPath);
                }

                // 4. 等待视频上传处理完成
                waitForUploadComplete(page, platform);

                // 5. 填写标题
                if (title != null && !title.isBlank()) {
                    log.info("Filling title for {}: {}", platform.getCode(), title);
                    Locator titleInput = page.locator(config.getTitleInputSelector()).first();
                    titleInput.waitFor(new Locator.WaitForOptions().setTimeout(30000));
                    titleInput.click();
                    titleInput.fill(title);
                }

                // 6. 填写话题标签
                if (hashtags != null && !hashtags.isBlank()) {
                    log.info("Filling hashtags for {}: {}", platform.getCode(), hashtags);
                    Locator tagInput = page.locator(config.getHashtagInputSelector()).first();
                    tagInput.waitFor(new Locator.WaitForOptions().setTimeout(15000));
                    tagInput.click();
                    tagInput.fill(hashtags);
                }

                // 7. 点击发布按钮
                log.info("Clicking publish button for {}", platform.getCode());
                Locator submitBtn = page.locator(config.getSubmitButtonSelector()).first();
                submitBtn.waitFor(new Locator.WaitForOptions().setTimeout(15000));
                submitBtn.click();

                // 8. 等待发布结果
                page.waitForTimeout(10000);

                // 9. 提取结果
                resultPostId = extractPostId(page, platform);

                log.info("Publish completed for {}: postId={}", platform.getCode(), resultPostId);

            } finally {
                page.close();
            }

            if (resultPostId == null || resultPostId.isBlank()) {
                throw new IllegalStateException("Publish succeeded but platform post id was not detected");
            }
            return resultPostId;

        } catch (Exception e) {
            log.error("Browser automation publish failed for {}: {}", platform.getCode(), e.getMessage(), e);
            throw new RuntimeException("Browser automation publish failed for " + platform.getCode(), e);
        } finally {
            if (context != null) {
                context.close();
            }
        }
    }

    /**
     * 查询已发布内容的平台状态。
     */
    public String queryStatus(PlatformType platform, String cookiesJson, String platformPostId) {
        if (cookiesJson == null || cookiesJson.isBlank()) {
            throw new IllegalStateException("Platform " + platform.getCode() + " has no cookies configured");
        }
        throw new UnsupportedOperationException("Real publish status query is not implemented for " + platform.getCode());
    }

    /**
     * 确保浏览器实例启动。
     */
    private synchronized void ensureBrowser() {
        if (playwright == null) {
            playwright = Playwright.create();
        }
        if (browser == null || !browser.isConnected()) {
            List<String> args = new ArrayList<>();
            args.add("--disable-blink-features=AutomationControlled");
            args.add("--no-sandbox");
            args.add("--disable-dev-shm-usage");
            browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
                    .setHeadless(headless)
                    .setArgs(args));
            log.info("Playwright Chromium browser launched (headless={})", headless);
        }
    }

    /**
     * 解析 cookie JSON 数组字符串为 Playwright Cookie 列表。
     * 格式: [{"name":"sessionid","value":"xxx","domain":".douyin.com"}, ...]
     */
    private List<Cookie> parseCookies(String cookiesJson) {
        try {
            List<Map<String, Object>> rawCookies = objectMapper.readValue(
                    cookiesJson, new TypeReference<List<Map<String, Object>>>() {});

            List<Cookie> result = new ArrayList<>();
            for (Map<String, Object> raw : rawCookies) {
                Cookie cookie = new Cookie(
                        (String) raw.get("name"),
                        (String) raw.get("value")
                );
                if (raw.containsKey("domain")) {
                    cookie.setDomain((String) raw.get("domain"));
                }
                if (raw.containsKey("path")) {
                    cookie.setPath((String) raw.get("path"));
                }
                if (raw.containsKey("httpOnly")) {
                    cookie.setHttpOnly((boolean) raw.get("httpOnly"));
                }
                if (raw.containsKey("secure")) {
                    cookie.setSecure((boolean) raw.get("secure"));
                }
                Object sameSite = raw.get("sameSite");
                if (sameSite instanceof String s) {
                    try {
                        cookie.setSameSite(SameSiteAttribute.valueOf(s.toUpperCase()));
                    } catch (IllegalArgumentException ignore) {
                        cookie.setSameSite(SameSiteAttribute.LAX);
                    }
                }
                Object expires = raw.get("expirationDate");
                if (expires instanceof Number n && n.doubleValue() > 0) {
                    cookie.setExpires(n.doubleValue());
                }
                result.add(cookie);
            }
            return result;
        } catch (Exception e) {
            log.error("Failed to parse cookies JSON: {}", cookiesJson, e);
            throw new IllegalArgumentException("Failed to parse cookies JSON", e);
        }
    }

    /**
     * 判断当前 URL 是否在登录页。
     */
    private boolean isLoginPage(PlatformType platform, String currentUrl) {
        String lower = currentUrl.toLowerCase();
        return switch (platform) {
            case DOUYIN ->
                    lower.contains("login") || lower.contains("passport") || lower.contains("sso");
            case KUAISHOU ->
                    lower.contains("login") || lower.contains("passport");
            case WECHAT_CHANNEL ->
                    lower.contains("login") || lower.contains("wx.qq.com");
            case XIAOHONGSHU ->
                    lower.contains("login") || lower.contains("signin");
        };
    }

    /**
     * 等待视频上传完成。
     */
    private void waitForUploadComplete(Page page, PlatformType platform) {
        int waitMs = switch (platform) {
            case DOUYIN -> 30000;
            case KUAISHOU -> 20000;
            case WECHAT_CHANNEL -> 25000;
            case XIAOHONGSHU -> 20000;
        };
        page.waitForTimeout(waitMs);
        try {
            page.waitForLoadState(LoadState.NETWORKIDLE,
                    new Page.WaitForLoadStateOptions().setTimeout(Math.min(waitMs * 2L, 60000)));
        } catch (Exception e) {
            log.debug("Network idle timeout after upload for {}, continuing...", platform.getCode());
        }
    }

    /**
     * 从页面提取发布的 post ID。
     */
    private String extractPostId(Page page, PlatformType platform) {
        String currentUrl = page.url();
        log.info("{} final URL: {}", platform.getCode(), currentUrl);

        String[] idParams = {"id", "workId", "videoId", "noteId", "postId", "contentId"};
        for (String param : idParams) {
            String id = extractUrlParam(currentUrl, param);
            if (id != null && !id.isBlank()) {
                return platform.getCode() + "_" + id;
            }
        }

        String path = extractPath(currentUrl);
        String[] parts = path.split("/");
        for (int i = parts.length - 1; i >= 0; i--) {
            if (parts[i].matches("\\d+")) {
                return platform.getCode() + "_" + parts[i];
            }
        }

        return null;
    }

    private String extractUrlParam(String url, String param) {
        String prefix = param + "=";
        int idx = url.indexOf(prefix);
        if (idx > 0) {
            int start = idx + prefix.length();
            int end = url.indexOf("&", start);
            if (end < 0) {
                end = url.indexOf("#", start);
            }
            if (end < 0) {
                end = url.length();
            }
            return url.substring(start, end);
        }
        return null;
    }

    private String extractPath(String url) {
        int idx = url.indexOf("//");
        if (idx > 0) {
            idx = url.indexOf("/", idx + 2);
            if (idx > 0) {
                int qIdx = url.indexOf("?", idx);
                if (qIdx > 0) {
                    return url.substring(idx, qIdx);
                }
                return url.substring(idx);
            }
        }
        return url;
    }

    /**
     * 关闭浏览器，释放资源。
     */
    public synchronized void shutdown() {
        if (browser != null) {
            try {
                browser.close();
            } catch (Exception e) {
                log.debug("Error closing browser: {}", e.getMessage());
            }
            browser = null;
        }
        if (playwright != null) {
            try {
                playwright.close();
            } catch (Exception e) {
                log.debug("Error closing playwright: {}", e.getMessage());
            }
            playwright = null;
        }
        log.info("Playwright browser automation shut down");
    }
}
