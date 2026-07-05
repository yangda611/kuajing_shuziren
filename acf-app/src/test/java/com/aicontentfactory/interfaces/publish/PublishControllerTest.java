package com.aicontentfactory.interfaces.publish;

import com.aicontentfactory.domain.avatar.model.AvatarProfile;
import com.aicontentfactory.domain.avatar.repository.AvatarProfileRepository;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskHandler;
import com.aicontentfactory.domain.voice.model.VoiceProfile;
import com.aicontentfactory.domain.voice.repository.VoiceProfileRepository;
import com.aicontentfactory.infrastructure.taskqueue.MockTaskQueueService;
import com.aicontentfactory.interfaces.avatar.dto.GenerateAvatarRequest;
import com.aicontentfactory.interfaces.compose.dto.GenerateComposeRequest;
import com.aicontentfactory.interfaces.content.dto.ParseContentRequest;
import com.aicontentfactory.interfaces.publish.dto.BindAccountRequest;
import com.aicontentfactory.interfaces.publish.dto.CreatePublishRequest;
import com.aicontentfactory.interfaces.publish.dto.ImportCookiesRequest;
import com.aicontentfactory.interfaces.user.dto.RegisterRequest;
import com.aicontentfactory.interfaces.voice.dto.GenerateVoiceRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class PublishControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MockTaskQueueService mockTaskQueueService;

    @Autowired
    private List<TaskHandler> handlers;

    @Autowired
    private VoiceProfileRepository voiceProfileRepository;

    @Autowired
    private AvatarProfileRepository avatarProfileRepository;

    private static String userToken;
    private static Long userId;
    private static String traceId;
    private static Long contentDraftId;
    private static Long voiceProfileId;
    private static Long voiceClipId;
    private static Long avatarProfileId;
    private static Long avatarClipId;
    private static Long composeWorkId;
    private static Long douyinAccountId;
    private static Long kuaishouAccountId;
    private static Long wechatAccountId;
    private static Long xiaohongshuAccountId;

    @Test
    @Order(1)
    void registerAndSetupPipeline() throws Exception {
        // 注册
        RegisterRequest req = new RegisterRequest();
        req.setPhone("13820000555");
        req.setPassword("123456");
        String resp = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        userToken = objectMapper.readTree(resp).get("data").get("token").asText();
        userId = objectMapper.readTree(resp).get("data").get("userId").asLong();

        // 使用 seed avatar profile
        List<AvatarProfile> profiles = avatarProfileRepository.findByUserId(userId);
        if (profiles.isEmpty()) {
            AvatarProfile profile = AvatarProfile.create(userId, "测试数字人形象");
            profile.setProviderAvatarId("MOCK", "MOCK_AVATAR_ID_SEED");
            profile = avatarProfileRepository.save(profile);
            avatarProfileId = profile.getId();
        } else {
            avatarProfileId = profiles.get(0).getId();
        }

        // 创建音色档案
        VoiceProfile voiceProfile = VoiceProfile.create(userId, "测试音色", "zh");
        voiceProfile.setProviderVoiceId("MOCK", "MOCK_VOICE_ID_SEED");
        voiceProfile = voiceProfileRepository.save(voiceProfile);
        voiceProfileId = voiceProfile.getId();
    }

    @Test
    @Order(2)
    void parseContent_shouldCreateDraft() throws Exception {
        ParseContentRequest req = new ParseContentRequest();
        req.setSourceType("TEXT_ONLY");
        req.setRawText("这是一段发布测试用的文案内容，用于验证跨平台发布功能。");
        req.setLanguage("zh");
        req.setPipelineMode("MANUAL");

        String resp = mockMvc.perform(post("/api/content/parse")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();

        traceId = objectMapper.readTree(resp).get("data").get("traceId").asText();
        contentDraftId = objectMapper.readTree(resp).get("data").get("id").asLong();

        // 清理自动入队的 CONTENT_REWRITE 任务
        TaskJob rewriteJob = mockTaskQueueService.tryClaim("cleanup-worker");
        if (rewriteJob != null) {
            mockTaskQueueService.markSuccess(rewriteJob.getId(), "{}");
        }
    }

    @Test
    @Order(3)
    void generateVoice_shouldCreateVoiceClip() throws Exception {
        GenerateVoiceRequest genReq = new GenerateVoiceRequest();
        genReq.setVoiceProfileId(voiceProfileId);
        genReq.setEmotion("neutral");
        genReq.setSpeed(1.0);

        String resp = mockMvc.perform(post("/api/voice/" + contentDraftId + "/generate")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(genReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();

        voiceClipId = objectMapper.readTree(resp).get("data").get("id").asLong();
    }

    @Test
    @Order(4)
    void processVoiceGen_soAudioIsReady() throws Exception {
        TaskHandler voiceHandler = handlers.stream()
                .filter(h -> h.supports("VOICE_GEN"))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("No VOICE_GEN handler found"));

        TaskJob job = mockTaskQueueService.tryClaim("test-worker");
        assertNotNull(job, "Expected a pending VOICE_GEN task to be claimed");
        assertEquals("VOICE_GEN", job.getTaskType());

        String result = voiceHandler.execute(job);
        assertNotNull(result);
        assertTrue(result.contains("audioUrl"), "Result should contain audioUrl");

        mockTaskQueueService.markSuccess(job.getId(), result);
    }

    @Test
    @Order(5)
    void generateAvatar_shouldCreateClipAndEnqueue() throws Exception {
        GenerateAvatarRequest genReq = new GenerateAvatarRequest();
        genReq.setAvatarProfileId(avatarProfileId);

        String resp = mockMvc.perform(post("/api/avatar/" + voiceClipId + "/generate")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(genReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();

        avatarClipId = objectMapper.readTree(resp).get("data").get("id").asLong();
        assertTrue(mockTaskQueueService.pendingCount() > 0,
                "Expected AVATAR_GEN task in queue");
    }

    @Test
    @Order(6)
    void processAvatarGen_soVideoIsReady() throws Exception {
        TaskHandler avatarHandler = handlers.stream()
                .filter(h -> h.supports("AVATAR_GEN"))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("No AVATAR_GEN handler found"));

        TaskJob job = mockTaskQueueService.tryClaim("test-worker");
        assertNotNull(job, "Expected a pending AVATAR_GEN task to be claimed");
        assertEquals("AVATAR_GEN", job.getTaskType());

        String result = avatarHandler.execute(job);
        assertNotNull(result);
        assertTrue(result.contains("videoUrl"), "Result should contain videoUrl");

        mockTaskQueueService.markSuccess(job.getId(), result);
    }

    @Test
    @Order(7)
    void generateCompose_shouldCreateWorkAndEnqueue() throws Exception {
        GenerateComposeRequest req = new GenerateComposeRequest();
        req.setCoverTitle("发布测试标题");
        req.setCoverSubtitle("发布测试副标题");
        req.setSubtitleText("字幕文案测试。");
        req.setSubtitleLanguage("zh");
        req.setTemplateCode("DEFAULT_TEMPLATE");
        req.setSmartClipEnabled(true);

        String resp = mockMvc.perform(post("/api/compose/" + avatarClipId + "/generate")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();

        composeWorkId = objectMapper.readTree(resp).get("data").get("id").asLong();
        assertTrue(mockTaskQueueService.pendingCount() > 0,
                "Expected COMPOSE task in queue");
    }

    @Test
    @Order(8)
    void processCompose_soFinalVideoIsReady() throws Exception {
        TaskHandler composeHandler = handlers.stream()
                .filter(h -> h.supports("COMPOSE"))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("No COMPOSE handler found"));

        TaskJob job = mockTaskQueueService.tryClaim("test-worker");
        assertNotNull(job, "Expected a pending COMPOSE task to be claimed");
        assertEquals("COMPOSE", job.getTaskType());

        String result = composeHandler.execute(job);
        assertNotNull(result);
        assertTrue(result.contains("finalVideoUrl"), "Result should contain finalVideoUrl");

        mockTaskQueueService.markSuccess(job.getId(), result);
    }

    @Test
    @Order(9)
    void bindAccount_douyin_shouldSucceed() throws Exception {
        BindAccountRequest req = new BindAccountRequest();
        req.setPlatform("douyin");
        req.setPlatformAccountId("douyin_test_account_001");

        String resp = mockMvc.perform(post("/api/publish/accounts")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.platform").value("douyin"))
                .andExpect(jsonPath("$.data.platformAccountId").value("douyin_test_account_001"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andReturn().getResponse().getContentAsString();

        douyinAccountId = objectMapper.readTree(resp).get("data").get("id").asLong();
        assertNotNull(douyinAccountId);
    }

    @Test
    @Order(10)
    void bindAccount_kuaishou_shouldSucceed() throws Exception {
        BindAccountRequest req = new BindAccountRequest();
        req.setPlatform("kuaishou");
        req.setPlatformAccountId("kuaishou_test_account_001");

        String resp = mockMvc.perform(post("/api/publish/accounts")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.platform").value("kuaishou"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andReturn().getResponse().getContentAsString();

        kuaishouAccountId = objectMapper.readTree(resp).get("data").get("id").asLong();
        assertNotNull(kuaishouAccountId);
    }

    @Test
    @Order(11)
    void bindAccount_wechatChannel_shouldSucceed() throws Exception {
        BindAccountRequest req = new BindAccountRequest();
        req.setPlatform("wechat_channel");
        req.setPlatformAccountId("wechat_test_account_001");

        String resp = mockMvc.perform(post("/api/publish/accounts")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.platform").value("wechat_channel"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andReturn().getResponse().getContentAsString();

        wechatAccountId = objectMapper.readTree(resp).get("data").get("id").asLong();
        assertNotNull(wechatAccountId);
    }

    @Test
    @Order(12)
    void bindAccount_xiaohongshu_shouldSucceed() throws Exception {
        BindAccountRequest req = new BindAccountRequest();
        req.setPlatform("xiaohongshu");
        req.setPlatformAccountId("xiaohongshu_test_account_001");

        String resp = mockMvc.perform(post("/api/publish/accounts")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.platform").value("xiaohongshu"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andReturn().getResponse().getContentAsString();

        xiaohongshuAccountId = objectMapper.readTree(resp).get("data").get("id").asLong();
        assertNotNull(xiaohongshuAccountId);
    }

    @Test
    @Order(13)
    void importCookies_shouldSucceed() throws Exception {
        ImportCookiesRequest cookiesReq = new ImportCookiesRequest();
        cookiesReq.setCookies("[{\"name\":\"sessionid\",\"value\":\"test123\",\"domain\":\".douyin.com\",\"path\":\"/\"}]");

        mockMvc.perform(post("/api/publish/accounts/" + douyinAccountId + "/cookies")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cookiesReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.cookiesJson").isNotEmpty())
                .andExpect(jsonPath("$.data.cookiesJson").value(cookiesReq.getCookies()));
    }

    @Test
    @Order(14)
    void getAccounts_shouldListAllBoundAccounts() throws Exception {
        String resp = mockMvc.perform(get("/api/publish/accounts")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(4))
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    @Order(15)
    void createPublishTasks_shouldEnqueueForEachPlatform() throws Exception {
        CreatePublishRequest req = new CreatePublishRequest();
        req.setComposeWorkId(composeWorkId);
        req.setPublishTitle("跨平台发布测试标题");
        req.setHashtags("#测试 #AI #数字人");
        req.setPublishMode("MANUAL");
        req.setPlatformAccountIds(Arrays.asList(
                douyinAccountId, kuaishouAccountId, wechatAccountId, xiaohongshuAccountId));

        String resp = mockMvc.perform(post("/api/publish/tasks")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(4))
                .andExpect(jsonPath("$.data[0].publishTitle").value("跨平台发布测试标题"))
                .andExpect(jsonPath("$.data[0].hashtags").value("#测试 #AI #数字人"))
                .andExpect(jsonPath("$.data[0].status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();

        // 验证 4 个 PUBLISH 任务已入队
        assertEquals(4, mockTaskQueueService.pendingCount(),
                "Expected 4 PUBLISH tasks in queue");
    }

    @Test
    @Order(16)
    void processPublishTasks_shouldSetAllToSuccess() throws Exception {
        TaskHandler publishHandler = handlers.stream()
                .filter(h -> h.supports("PUBLISH"))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("No PUBLISH handler found"));

        // 处理所有 4 个 PUBLISH 任务
        for (int i = 0; i < 4; i++) {
            TaskJob job = mockTaskQueueService.tryClaim("test-worker");
            assertNotNull(job, "Expected a pending PUBLISH task #" + (i + 1) + " to be claimed");
            assertEquals("PUBLISH", job.getTaskType());

            String result = publishHandler.execute(job);
            assertNotNull(result);
            assertTrue(result.contains("platformPostId"), "Result should contain platformPostId");

            mockTaskQueueService.markSuccess(job.getId(), result);
        }

        // 验证队列已空
        assertEquals(0, mockTaskQueueService.pendingCount(),
                "All PUBLISH tasks should be processed");
    }

    @Test
    @Order(17)
    void getTasksByTraceId_shouldReturnFourSuccessTasks() throws Exception {
        String resp = mockMvc.perform(get("/api/publish/tasks/" + traceId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(4))
                .andReturn().getResponse().getContentAsString();

        // 验证每个任务都标记为 SUCCESS 且有 platformPostId
        for (int i = 0; i < 4; i++) {
            String status = objectMapper.readTree(resp).get("data").get(i).get("status").asText();
            String postId = objectMapper.readTree(resp).get("data").get(i).get("platformPostId").asText();
            assertEquals("SUCCESS", status, "Task " + i + " should be SUCCESS");
            assertTrue(postId.startsWith("MOCK_POST_"), "Task " + i + " should have MOCK_POST_ id");
        }
    }

    @Test
    @Order(18)
    void unbindAccount_shouldSucceed() throws Exception {
        mockMvc.perform(delete("/api/publish/accounts/" + xiaohongshuAccountId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        // 验证解绑后账号列表仍为4（xiaohongshu显示为REVOKED）
        String listResp = mockMvc.perform(get("/api/publish/accounts")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(4))
                .andReturn().getResponse().getContentAsString();

        // 验证xiaohongshu账号状态为REVOKED
        String revokedStatus = objectMapper.readTree(listResp).get("data").get(3).get("status").asText();
        assertEquals("REVOKED", revokedStatus, "Xiaohongshu account should be REVOKED");
    }

    @Test
    @Order(19)
    void getAccounts_withoutToken_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/publish/accounts"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(20)
    void bindAccount_withoutToken_shouldReturn401() throws Exception {
        BindAccountRequest req = new BindAccountRequest();
        req.setPlatform("douyin");
        req.setPlatformAccountId("test");

        mockMvc.perform(post("/api/publish/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(21)
    void createTasks_withoutToken_shouldReturn401() throws Exception {
        CreatePublishRequest req = new CreatePublishRequest();
        req.setComposeWorkId(1L);
        req.setPlatformAccountIds(Arrays.asList(1L));

        mockMvc.perform(post("/api/publish/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(22)
    void getTasksByTraceId_withoutToken_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/publish/tasks/some-trace"))
                .andExpect(status().isUnauthorized());
    }
}
