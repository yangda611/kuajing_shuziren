package com.aicontentfactory.interfaces.admin;

import com.aicontentfactory.interfaces.admin.dto.AdjustMembershipRequest;
import com.aicontentfactory.interfaces.admin.dto.ChangeUserRoleRequest;
import com.aicontentfactory.interfaces.admin.dto.CreatePromotionRequest;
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

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private static String adminToken;
    private static Long adminUserId;
    private static String normalUserToken;
    private static Long normalUserId;

    @Test
    @Order(1)
    void registerAdminAndGetToken() throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setPhone("15656561521");
        req.setPassword("admin123");
        String resp = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        adminToken = objectMapper.readTree(resp).get("data").get("token").asText();
        adminUserId = objectMapper.readTree(resp).get("data").get("userId").asLong();
    }

    @Test
    @Order(2)
    void registerNormalUser_shouldNotAccessAdmin() throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setPhone("13820000002");
        req.setPassword("user123");
        String resp = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        normalUserToken = objectMapper.readTree(resp).get("data").get("token").asText();
        normalUserId = objectMapper.readTree(resp).get("data").get("userId").asLong();

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + normalUserToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(3)
    void dashboard_shouldReturnMetrics() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.totalUsers").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.adminUsers").value(greaterThanOrEqualTo(1)));
    }

    @Test
    @Order(4)
    void superAdmin_shouldAssignAdminRole() throws Exception {
        ChangeUserRoleRequest req = new ChangeUserRoleRequest();
        req.setRole("ADMIN");

        mockMvc.perform(post("/api/admin/users/" + normalUserId + "/role")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.role").value("ADMIN"));

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + normalUserToken))
                .andExpect(status().isOk());
    }

    @Test
    @Order(5)
    void admin_shouldNotAssignAdminRole() throws Exception {
        RegisterRequest registerRequest = new RegisterRequest();
        registerRequest.setPhone("13820000003");
        registerRequest.setPassword("user123");
        String registerResp = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString();
        Long targetUserId = objectMapper.readTree(registerResp).get("data").get("userId").asLong();

        ChangeUserRoleRequest roleRequest = new ChangeUserRoleRequest();
        roleRequest.setRole("ADMIN");
        mockMvc.perform(post("/api/admin/users/" + targetUserId + "/role")
                        .header("Authorization", "Bearer " + normalUserToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(roleRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    @Order(6)
    void listUsers_shouldReturnPaginatedUsers() throws Exception {
        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.pageNo").value(1))
                .andExpect(jsonPath("$.data.data").isArray());
    }

    @Test
    @Order(7)
    void listUsers_withPhoneFilter_shouldReturnFiltered() throws Exception {
        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("page", "1")
                        .param("size", "10")
                        .param("phone", "15656561521"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.data[0].phone").value("15656561521"));
    }

    @Test
    @Order(8)
    void adjustMembership_shouldSetExpireTime() throws Exception {
        AdjustMembershipRequest req = new AdjustMembershipRequest();
        req.setTotalMonths(12);

        mockMvc.perform(post("/api/admin/users/" + adminUserId + "/adjust-membership")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.userId").value(adminUserId))
                .andExpect(jsonPath("$.data.expireTime").isNotEmpty())
                .andExpect(jsonPath("$.data.active").value(true))
                .andExpect(jsonPath("$.data.status").value(1));
    }

    @Test
    @Order(9)
    void adjustMembership_nonexistentUser_shouldReturnError() throws Exception {
        AdjustMembershipRequest req = new AdjustMembershipRequest();
        req.setTotalMonths(12);

        mockMvc.perform(post("/api/admin/users/99999/adjust-membership")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @Order(10)
    void listOrders_shouldReturnPaginatedOrders() throws Exception {
        // First, create an order by calling the membership API
        CreateOrderRequest orderReq = new CreateOrderRequest();
        orderReq.setPlanCode("ANNUAL");
        mockMvc.perform(post("/api/membership/orders")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        // Now list orders via admin API
        mockMvc.perform(get("/api/admin/orders")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.data").isArray());
    }

    @Test
    @Order(11)
    void listOrders_withStatusFilter_shouldReturnFiltered() throws Exception {
        mockMvc.perform(get("/api/admin/orders")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("page", "1")
                        .param("size", "10")
                        .param("status", "PAID"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    @Order(12)
    void listPromotions_shouldReturnAll() throws Exception {
        mockMvc.perform(get("/api/admin/promotions")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(greaterThanOrEqualTo(1)));
    }

    @Test
    @Order(13)
    void createPromotion_shouldSucceed() throws Exception {
        CreatePromotionRequest req = new CreatePromotionRequest();
        req.setCode("HALF_PRICE_2026");
        req.setApplicablePlanCode("ANNUAL");
        req.setGiftMonths(6);
        req.setValidFrom(LocalDateTime.now().minusDays(1));
        req.setValidTo(LocalDateTime.now().plusMonths(6));
        req.setMaxUsesPerUser(1);

        mockMvc.perform(post("/api/admin/promotions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.code").value("HALF_PRICE_2026"))
                .andExpect(jsonPath("$.data.giftMonths").value(6))
                .andExpect(jsonPath("$.data.enabled").value(true));
    }

    @Test
    @Order(14)
    void createPromotion_duplicateCode_shouldReturnError() throws Exception {
        CreatePromotionRequest req = new CreatePromotionRequest();
        req.setCode("HALF_PRICE_2026");
        req.setApplicablePlanCode("ANNUAL");
        req.setGiftMonths(6);
        req.setValidFrom(LocalDateTime.now().minusDays(1));
        req.setValidTo(LocalDateTime.now().plusMonths(6));
        req.setMaxUsesPerUser(1);

        mockMvc.perform(post("/api/admin/promotions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    @Order(15)
    void disablePromotion_shouldSucceed() throws Exception {
        mockMvc.perform(post("/api/admin/promotions/HALF_PRICE_2026/disable")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    @Order(16)
    void disablePromotion_nonexistent_shouldReturnError() throws Exception {
        mockMvc.perform(post("/api/admin/promotions/NONEXISTENT/disable")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    @Order(17)
    void adminWithoutToken_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isUnauthorized());
    }
}
