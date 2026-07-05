package com.aicontentfactory.interfaces.avatar;

import com.aicontentfactory.domain.avatar.model.AvatarProfile;
import com.aicontentfactory.domain.avatar.repository.AvatarProfileRepository;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskHandler;
import com.aicontentfactory.domain.voice.model.VoiceClip;
import com.aicontentfactory.domain.voice.model.VoiceProfile;
import com.aicontentfactory.domain.voice.repository.VoiceClipRepository;
import com.aicontentfactory.domain.voice.repository.VoiceProfileRepository;
import com.aicontentfactory.infrastructure.taskqueue.MockTaskQueueService;
import com.aicontentfactory.interfaces.avatar.dto.GenerateAvatarRequest;
import com.aicontentfactory.interfaces.content.dto.ParseContentRequest;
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

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AvatarControllerTest {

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
    private VoiceClipRepository voiceClipRepository;

    @Autowired
    private AvatarProfileRepository avatarProfileRepository;

    private static String userToken;
    private static Long userId;
    private static String traceId;
    private static Long contentDraftId;
    private static Long voiceProfileId;
    private static Long voiceClipId;
    private static Long avatarProfileId;

    @Test
    @Order(1)
    void registerAndSetup() throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setPhone("13820000888");
        req.setPassword("123456");
        String resp = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        userToken = objectMapper.readTree(resp).get("data").get("token").asText();
        userId = objectMapper.readTree(resp).get("data").get("userId").asLong();

        // 使用 seed 的 avatar profile
        List<AvatarProfile> profiles = avatarProfileRepository.findByUserId(userId);
        if (profiles.isEmpty()) {
            AvatarProfile profile = AvatarProfile.create(userId, "测试数字人形象");
            profile.setProviderAvatarId("MOCK", "MOCK_AVATAR_ID_SEED");
            profile = avatarProfileRepository.save(profile);
            avatarProfileId = profile.getId();
        } else {
            avatarProfileId = profiles.get(0).getId();
        }

        // 创建一个音色档案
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
        req.setRawText("这是一段数字人视频测试文案内容。");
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

        // 清理 CONTENT_REWRITE 任务（parse 自动入队的）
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
        // 先确认形象档案存在
        String profilesResp = mockMvc.perform(get("/api/avatar/profiles")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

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

        // 验证 AVATAR_GEN 任务已入队
        assertTrue(mockTaskQueueService.pendingCount() > 0,
                "Expected AVATAR_GEN task in queue");
    }

    @Test
    @Order(6)
    void workerShouldProcessAvatarGenTask() throws Exception {
        TaskHandler avatarHandler = handlers.stream()
                .filter(h -> h.supports("AVATAR_GEN"))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("No AVATAR_GEN handler found"));

        // Claim the task
        TaskJob job = mockTaskQueueService.tryClaim("test-worker");
        assertNotNull(job, "Expected a pending AVATAR_GEN task to be claimed");
        assertEquals("AVATAR_GEN", job.getTaskType());

        // Execute the handler
        String result = avatarHandler.execute(job);
        assertNotNull(result);
        assertTrue(result.contains("videoUrl"), "Result should contain videoUrl");

        // Mark success
        mockTaskQueueService.markSuccess(job.getId(), result);

        // Verify the avatar clip was updated via API
        String resp = mockMvc.perform(get("/api/avatar/clips/" + traceId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].videoUrl").isNotEmpty())
                .andExpect(jsonPath("$.data[0].status").value("SUCCESS"))
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    @Order(7)
    void generateAvatar_withoutToken_shouldReturn401() throws Exception {
        GenerateAvatarRequest genReq = new GenerateAvatarRequest();
        genReq.setAvatarProfileId(1L);

        mockMvc.perform(post("/api/avatar/1/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(genReq)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(8)
    void getClipsByTraceId_withoutToken_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/avatar/clips/some-trace-id"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(9)
    void getProfiles_withoutToken_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/avatar/profiles"))
                .andExpect(status().isUnauthorized());
    }
}
