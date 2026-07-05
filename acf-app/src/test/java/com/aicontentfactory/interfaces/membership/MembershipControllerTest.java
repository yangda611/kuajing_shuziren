package com.aicontentfactory.interfaces.membership;

import com.aicontentfactory.interfaces.membership.dto.CreateOrderRequest;
import com.aicontentfactory.interfaces.user.dto.RegisterRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class MembershipControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private static String userToken;

    @Test
    @Order(1)
    void registerAndGetToken() throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setPhone("13810000001");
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
    void getPlans_shouldReturnPlans() throws Exception {
        mockMvc.perform(get("/api/membership/plans")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    @Order(3)
    void createOrder_shouldReturnOrder() throws Exception {
        CreateOrderRequest req = new CreateOrderRequest();
        req.setPlanCode("ANNUAL");

        mockMvc.perform(post("/api/membership/orders")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.orderNo").isNotEmpty())
                .andExpect(jsonPath("$.data.amount").value(1980.00))
                .andExpect(jsonPath("$.data.paidMonths").value(12))
                .andExpect(jsonPath("$.data.status").value("PAID"));
    }

    @Test
    @Order(4)
    void getMyMembership_shouldReturnActive() throws Exception {
        mockMvc.perform(get("/api/membership/me")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    @Order(5)
    void getMembershipPlansWithoutToken_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/membership/plans"))
                .andExpect(status().isUnauthorized());
    }
}
