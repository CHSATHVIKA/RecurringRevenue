package com.klef.sdp;

import com.jayway.jsonpath.JsonPath;
import com.klef.sdp.client.PaymentClient;
import com.klef.sdp.client.UserClient;
import com.klef.sdp.dto.PaymentResponseDto;
import com.klef.sdp.dto.UserResponse;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Integration test: controller + security + validation + JPA (H2). Other services are mocked.
@SpringBootTest
@AutoConfigureMockMvc
class SubscriptionServiceApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @MockitoBean
    private UserClient userClient;

    @MockitoBean
    private PaymentClient paymentClient;

    @BeforeEach
    void setUp() {
        when(userClient.getUserById(anyLong())).thenReturn(new UserResponse());
        PaymentResponseDto ok = new PaymentResponseDto();
        ok.setStatus("SUCCESS");
        when(paymentClient.processPayment(any())).thenReturn(ok);
        when(paymentClient.getRevenueSummary()).thenReturn(Map.of("totalCollected", 49.99));
    }

    private String token(String role) {
        return "Bearer " + Jwts.builder()
                .setSubject(role.toLowerCase() + "@gmail.com")
                .claim("role", role)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + 3_600_000))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();
    }

    @Test
    void contextLoads() {
    }

    @Test
    void fullLifecycleWithHistoryAndAnalytics() throws Exception {

        // create -> ACTIVE
        String created = mockMvc.perform(post("/subscription/add")
                        .header("Authorization", token("USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "userId": 1, "planName": "PREMIUM", "currency": "INR", "amount": 499.00 }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.autoRenew").value(true))
                .andReturn().getResponse().getContentAsString();

        Integer id = JsonPath.read(created, "$.subscriptionId");

        // renew -> renewalCount 1
        mockMvc.perform(put("/subscription/renew/" + id).header("Authorization", token("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.renewalCount").value(1));

        // turn auto-renew off
        mockMvc.perform(put("/subscription/auto-renew/" + id + "?enabled=false").header("Authorization", token("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autoRenew").value(false));

        // history: CREATED, ACTIVATED, RENEWED, AUTO_RENEW_OFF  (OneToMany relationship)
        mockMvc.perform(get("/subscription/history/" + id).header("Authorization", token("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].action").value("CREATED"))
                .andExpect(jsonPath("$[1].action").value("ACTIVATED"))
                .andExpect(jsonPath("$[2].action").value("RENEWED"))
                .andExpect(jsonPath("$[3].action").value("AUTO_RENEW_OFF"));

        // analytics as ADMIN -> MRR includes this subscription, collected revenue from PaymentService
        mockMvc.perform(get("/subscription/analytics").header("Authorization", token("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mrr").exists())
                .andExpect(jsonPath("$.planBreakdown.PREMIUM.activeCount").exists())
                .andExpect(jsonPath("$.collectedRevenue.totalCollected").value(49.99));

        // cancel, then cancel again -> 409
        mockMvc.perform(put("/subscription/cancel/" + id).header("Authorization", token("USER")))
                .andExpect(status().isOk());
        mockMvc.perform(put("/subscription/cancel/" + id).header("Authorization", token("USER")))
                .andExpect(status().isConflict());
    }

    @Test
    void autoRenewalJobRenewsDueSubscription() throws Exception {

        String created = mockMvc.perform(post("/subscription/add")
                        .header("Authorization", token("USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "userId": 2, "planName": "BASIC", "startDate": "2026-09-01", "endDate": "2026-10-01" }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Integer id = JsonPath.read(created, "$.subscriptionId");

        mockMvc.perform(post("/subscription/billing/run").header("Authorization", token("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autoRenewed").isNumber());

        mockMvc.perform(get("/subscription/get/" + id).header("Authorization", token("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.renewalCount").value(1));
    }

    @Test
    void upcomingDeductionNoticeAndAutopayToggle() throws Exception {

        String created = mockMvc.perform(post("/subscription/add")
                        .header("Authorization", token("USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "userId": 7, "planName": "STANDARD", "startDate": "%s", "endDate": "%s" }
                                """.formatted(java.time.LocalDate.now().minusDays(28), java.time.LocalDate.now().plusDays(2))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Integer id = JsonPath.read(created, "$.subscriptionId");

        // charge in 2 days -> notice shown
        mockMvc.perform(get("/subscription/upcoming-deductions/7").header("Authorization", token("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].subscriptionId").value(id))
                .andExpect(jsonPath("$[0].amount").value(19.99))
                .andExpect(jsonPath("$[0].message").exists());

        // autopay off -> no notice
        mockMvc.perform(put("/subscription/" + id + "/autopay/off").header("Authorization", token("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autoRenew").value(false));
        mockMvc.perform(get("/subscription/upcoming-deductions/7").header("Authorization", token("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(put("/subscription/" + id + "/autopay/on").header("Authorization", token("USER")))
                .andExpect(jsonPath("$.autoRenew").value(true));
    }

    @Test
    void validationErrorsReturn400() throws Exception {

        mockMvc.perform(post("/subscription/add")
                        .header("Authorization", token("USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "userId": -1, "planName": "GOLD", "currency": "RUPEES", "amount": 0 }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.userId").exists())
                .andExpect(jsonPath("$.fieldErrors.planName").exists())
                .andExpect(jsonPath("$.fieldErrors.currency").exists())
                .andExpect(jsonPath("$.fieldErrors.amount").exists());
    }

    @Test
    void securityRules() throws Exception {

        mockMvc.perform(get("/subscription/all"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/subscription/all").header("Authorization", token("USER")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/subscription/analytics").header("Authorization", token("USER")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/subscription/all").header("Authorization", token("MANAGER")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/subscription/get/99999").header("Authorization", token("USER")))
                .andExpect(status().isNotFound());
    }
}
