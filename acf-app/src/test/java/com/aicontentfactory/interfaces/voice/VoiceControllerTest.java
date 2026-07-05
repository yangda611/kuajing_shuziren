package com.aicontentfactory.interfaces.voice;

import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.domain.taskqueue.service.TaskHandler;
import com.aicontentfactory.domain.voice.model.VoiceProfile;
import com.aicontentfactory.domain.voice.repository.VoiceProfileRepository;
import com.aicontentfactory.infrastructure.taskqueue.MockTaskQueueService;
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
class VoiceControllerTest {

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

    private static String userToken;
    private static String traceId;
    private static Long contentDraftId;
    private static Long voiceProfileId;

    @Test
    @Order(1)
    void registerAndCreateProfile() throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setPhone("13820000999");
        req.setPassword("123456");
        String resp = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        userToken = objectMapper.readTree(resp).get("data").get("token").asText();

        VoiceProfile profile = VoiceProfile.create(objectMapper.readTree(resp).get("data").get("userId").asLong(), "测试音色", "zh");
        profile.setProviderVoiceId("MOCK", "MOCK_VOICE_ID_SEED");
        profile = voiceProfileRepository.save(profile);
        voiceProfileId = profile.getId();
    }

    @Test
    @Order(2)
    void parseContent_shouldCreateDraft() throws Exception {
        ParseContentRequest req = new ParseContentRequest();
        req.setSourceType("TEXT_ONLY");
        req.setRawText("这是一段配音测试文案内容。");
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

        TaskJob rewriteJob = mockTaskQueueService.tryClaim("cleanup-worker");
        if (rewriteJob != null) {
            mockTaskQueueService.markSuccess(rewriteJob.getId(), "{}");
        }
    }

    @Test
    @Order(3)
    void generateVoice_shouldCreateClipAndEnqueue() throws Exception {
        mockMvc.perform(get("/api/voice/profiles")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        GenerateVoiceRequest genReq = new GenerateVoiceRequest();
        genReq.setVoiceProfileId(voiceProfileId);
        genReq.setEmotion("happy");
        genReq.setSpeed(1.2);
        genReq.setLanguage("en");

        mockMvc.perform(post("/api/voice/" + contentDraftId + "/generate")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(genReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.language").value("en"));

        assertTrue(mockTaskQueueService.pendingCount() > 0);
    }

    @Test
    @Order(4)
    void workerShouldProcessVoiceGenTask() throws Exception {
        TaskHandler voiceHandler = handlers.stream()
                .filter(h -> h.supports("VOICE_GEN"))
                .findFirst()
                .orElseThrow();

        TaskJob job = mockTaskQueueService.tryClaim("test-worker");
        assertNotNull(job);
        assertEquals("VOICE_GEN", job.getTaskType());

        String result = voiceHandler.execute(job);
        assertNotNull(result);
        assertTrue(result.contains("audioUrl"));

        mockTaskQueueService.markSuccess(job.getId(), result);

        mockMvc.perform(get("/api/voice/clips/" + traceId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].audioUrl").isNotEmpty())
                .andExpect(jsonPath("$.data[0].status").value("SUCCESS"));
    }

    @Test
    @Order(5)
    void generateVoice_withoutToken_shouldReturn401() throws Exception {
        GenerateVoiceRequest genReq = new GenerateVoiceRequest();
        genReq.setVoiceProfileId(1L);
        genReq.setEmotion("neutral");
        genReq.setSpeed(1.0);
        genReq.setLanguage("zh");

        mockMvc.perform(post("/api/voice/1/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(genReq)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(6)
    void getClipsByTraceId_withoutToken_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/voice/clips/some-trace-id"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(7)
    void getProfiles_withoutToken_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/voice/profiles"))
                .andExpect(status().isUnauthorized());
    }
}
