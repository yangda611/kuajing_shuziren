package com.aicontentfactory.interfaces.handler;

import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void bizException_shouldReturnErrorCode() throws Exception {
        mockMvc.perform(get("/api/test/biz-exception"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.message").value("用户不存在"));
    }

    @Test
    void systemError_shouldNotExposeStackTrace() throws Exception {
        mockMvc.perform(get("/api/test/system-error"))
                .andExpect(status().is5xxServerError())
                .andExpect(jsonPath("$.code").value(99999))
                .andExpect(jsonPath("$.message").value("系统内部错误"));
    }
}
