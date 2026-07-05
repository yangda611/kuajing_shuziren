package com.aicontentfactory.interfaces.content;

import com.aicontentfactory.domain.taskqueue.service.TaskHandler;
import com.aicontentfactory.domain.taskqueue.model.TaskJob;
import com.aicontentfactory.infrastructure.repository.ContentDraftMapper;
import com.aicontentfactory.infrastructure.repository.ContentDraftDO;
import com.aicontentfactory.infrastructure.taskqueue.MockTaskQueueService;
import com.aicontentfactory.interfaces.content.dto.ParseContentRequest;
import com.aicontentfactory.interfaces.user.dto.RegisterRequest;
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
class ContentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MockTaskQueueService mockTaskQueueService;

    @Autowired
    private List<TaskHandler> handlers;

    @Autowired
    private ContentDraftMapper contentDraftMapper;

    private static String userToken;
    private static String traceId;
    private static Long draftId;

    @Test
    @Order(1)
    void registerAndGetToken() throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setPhone("13820000987");
        req.setPassword("123456");
        String resp = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        userToken = objectMapper.readTree(resp).get("data").get("token").asText();
    }

    @Test
    @Order(2)
    void parseTextContent_shouldCreateDraftAndEnqueue() throws Exception {
        ParseContentRequest req = new ParseContentRequest();
        req.setSourceType("TEXT_ONLY");
        req.setRawText("这是一段测试文案，用于验证内容流水线的完整流程。");
        req.setPipelineMode("MANUAL");

        String resp = mockMvc.perform(post("/api/content/parse")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.traceId").isNotEmpty())
                .andExpect(jsonPath("$.data.sourceType").value("TEXT_ONLY"))
                .andExpect(jsonPath("$.data.legalReviewStatus").value("NONE"))
                .andReturn().getResponse().getContentAsString();

        traceId = objectMapper.readTree(resp).get("data").get("traceId").asText();
        draftId = objectMapper.readTree(resp).get("data").get("id").asLong();
        assertEquals(0, mockTaskQueueService.pendingCount());
    }

    @Test
    @Order(3)
    void parseVideoContent_shouldKeepReferenceUrlAndDetectedLanguage() throws Exception {
        ParseContentRequest req = new ParseContentRequest();
        req.setSourceType("PARSE_VIDEO");
        req.setReferenceUrl("https://example.com/video.mp4");
        req.setPipelineMode("MANUAL");

        String resp = mockMvc.perform(post("/api/content/parse")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.sourceType").value("PARSE_VIDEO"))
                .andExpect(jsonPath("$.data.rawText").isNotEmpty())
                .andExpect(jsonPath("$.data.language").value("zh"))
                .andReturn().getResponse().getContentAsString();

        traceId = objectMapper.readTree(resp).get("data").get("traceId").asText();
        draftId = objectMapper.readTree(resp).get("data").get("id").asLong();
        ContentDraftDO persisted = contentDraftMapper.selectById(draftId);
        assertNotNull(persisted);
        assertEquals("https://example.com/video.mp4", persisted.getReferenceUrl());

    }

    @Test
    @Order(4)
    void triggerRewrite_shouldEnqueueTaskWithPlatform() throws Exception {
        ParseContentRequest req = new ParseContentRequest();
        req.setPlatform("DOUYIN");

        mockMvc.perform(post("/api/content/" + draftId + "/rewrite")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        assertTrue(mockTaskQueueService.pendingCount() > 0);
    }

    @Test
    @Order(5)
    void workerShouldProcessRewriteTask() throws Exception {
        var job = mockTaskQueueService.tryClaim("test-worker");
        assertNotNull(job);
        assertEquals("CONTENT_REWRITE", job.getTaskType());

        String result = handlers.stream()
                .filter(h -> h.supports("CONTENT_REWRITE"))
                .findFirst()
                .orElseThrow()
                .execute(job);
        mockTaskQueueService.markSuccess(job.getId(), result);

        mockMvc.perform(get("/api/content/" + traceId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.rewrittenText").isNotEmpty())
                .andExpect(jsonPath("$.data.optimizationPlatform").value("DOUYIN"));
    }

    @Test
    @Order(6)
    void triggerLegalReview_shouldEnqueueTask() throws Exception {
        mockMvc.perform(post("/api/content/" + draftId + "/legal-review")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        TaskJob peeked = mockTaskQueueService.peekNext();
        assertNotNull(peeked);
        assertEquals("LEGAL_REVIEW", peeked.getTaskType());
    }

    @Test
    @Order(7)
    void workerShouldProcessLegalReviewTask() throws Exception {
        var job = mockTaskQueueService.tryClaim("test-worker");
        assertNotNull(job);
        assertEquals("LEGAL_REVIEW", job.getTaskType());

        String result = handlers.stream()
                .filter(h -> h.supports("LEGAL_REVIEW"))
                .findFirst()
                .orElseThrow()
                .execute(job);
        assertNotNull(result);
        mockTaskQueueService.markSuccess(job.getId(), result);

        mockMvc.perform(get("/api/content/" + traceId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.legalReviewStatus").value("PASS"));
    }

    @Test
    @Order(8)
    void parse_withoutToken_shouldReturn401() throws Exception {
        ParseContentRequest req = new ParseContentRequest();
        req.setRawText("test");

        mockMvc.perform(post("/api/content/parse")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Order(9)
    void getByTraceId_withoutToken_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/content/some-trace-id"))
                .andExpect(status().isUnauthorized());
    }
}
