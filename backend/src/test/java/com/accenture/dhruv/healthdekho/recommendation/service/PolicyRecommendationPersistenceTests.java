package com.accenture.dhruv.healthdekho.recommendation.service;

import com.accenture.dhruv.healthdekho.config.JwtConfig;
import com.accenture.dhruv.healthdekho.customer.model.Customer;
import com.accenture.dhruv.healthdekho.customer.repository.CustomerRepository;
import com.accenture.dhruv.healthdekho.product.model.InsuranceProduct;
import com.accenture.dhruv.healthdekho.product.model.PremiumFrequency;
import com.accenture.dhruv.healthdekho.product.repository.InsuranceProductRepository;
import com.accenture.dhruv.healthdekho.recommendation.repository.PolicyRecommendationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.services.bedrockruntime.model.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.ai.model.chat=none",
        "spring.ai.bedrock.converse.chat.options.model=bedrock-fixture"
})
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
@Transactional
class PolicyRecommendationPersistenceTests {

    private static final String REASON = "Covers family medical expenses.";
    private static final String SUITABILITY = "Fits the requested type and five-year term.";

    @Autowired
    private CustomerRepository customers;

    @Autowired
    private InsuranceProductRepository products;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtConfig jwt;

    @Autowired
    private ObjectMapper mapper;

    @Autowired
    private PolicyRecommendationRepository recommendations;

    @Autowired
    private EntityManager entities;

    @MockitoBean
    private ChatModel chat;

    private Customer customer;
    private InsuranceProduct product;

    @BeforeEach
    void createEligibleCustomerAndProduct() {
        customer = new Customer();
        customer.setEmail(UUID.randomUUID() + "@example.test");
        customer.setFullName("Recommendation Fixture");
        customer.setPhone("1234567890");
        customer.setDateOfBirth(LocalDate.now().minusYears(30));
        customers.save(customer);

        product = new InsuranceProduct();
        product.setProductCode(UUID.randomUUID().toString().substring(0, 24));
        product.setPolicyName("Fixture health plan");
        product.setPolicyType("HEALTH");
        product.setTermYears(5);
        product.setPremiumFrequency(PremiumFrequency.MONTHLY);
        product.setPremiumAmount(new BigDecimal("400.00"));
        product.setSumInsured(new BigDecimal("500000.00"));
        product.setActive(true);
        product.setMinEntryAge(18);
        product.setMaxEntryAge(65);
        products.save(product);
    }

    @Test
    void returnsAndStoresOnlyUniqueRecommendationsFromTheEligibleCatalog() throws Exception {
        String choice = """
                {"productId":%d,"reason":"%s","suitabilityDescription":"%s"}
                """.formatted(product.getId(), REASON, SUITABILITY);
        var message = new AssistantMessage("""
                {"recommendations":[%s, %s,
                  {"productId":%d,"reason":"Outside the catalog.","suitabilityDescription":"No matching product."}]}
                """.formatted(choice, choice, Long.MAX_VALUE));
        when(chat.call(any(Prompt.class))).thenReturn(new ChatResponse(List.of(new Generation(message))));
        long originalCount = recommendations.count();

        var response = recommend()
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.calculatedAge").value(30))
                .andExpect(jsonPath("$.data.recommendations.length()").value(1))
                .andExpect(jsonPath("$.data.recommendations[0].termYears").value(5))
                .andExpect(jsonPath("$.data.recommendations[0].reason").value(REASON))
                .andExpect(jsonPath("$.data.recommendations[0].suitabilityDescription").value(SUITABILITY))
                .andReturn().getResponse();
        var result = mapper.readTree(response.getContentAsByteArray()).at("/data/recommendations/0");
        assertThat(result.path("productId").asLong()).isEqualTo(product.getId());

        entities.clear();
        var row = recommendations.findById(result.path("recommendationId").asLong()).orElseThrow();
        assertThat(row.getCustomer().getId()).isEqualTo(customer.getId());
        assertThat(row.getProduct().getId()).isEqualTo(product.getId());
        assertThat(row.getCustomerAge()).isEqualTo(30);
        assertThat(row.getCustomerGoal()).isEqualTo("Family cover");
        assertThat(row.getRecommendationReason()).isEqualTo(REASON);
        assertThat(row.getSuitabilityDescription()).isEqualTo(SUITABILITY);
        assertThat(row.getAiModel()).isEqualTo("bedrock-fixture");
        assertThat(recommendations.count()).isEqualTo(originalCount + 1);
    }

    @Test
    void bedrockRejectionReturnsRetryMessageAndLeavesPolicyBrowsingAvailable(CapturedOutput output) throws Exception {
        when(chat.call(any(Prompt.class))).thenThrow(AccessDeniedException.builder()
                .statusCode(403).requestId("mock-bedrock-403").message("Simulated provider denial").build());
        long originalCount = recommendations.count();

        recommend()
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errors[0].fieldName").value("recommendations"))
                .andExpect(jsonPath("$.errors[0].message").value(containsString("Please try again later")));

        assertThat(output.getAll()).contains("Amazon Bedrock rejected", "mock-bedrock-403");
        assertThat(recommendations.count()).isEqualTo(originalCount);
        mvc.perform(get("/api/policy/browse")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt.createToken(customer.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isNotEmpty());
    }

    private ResultActions recommend() throws Exception {
        var csrf = mvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn().getResponse();
        var csrfData = mapper.readTree(csrf.getContentAsByteArray()).path("data");
        return mvc.perform(post("/api/recommendations")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt.createToken(customer.getId()))
                .cookie(csrf.getCookie("XSRF-TOKEN"))
                .header(csrfData.path("headerName").asText(), csrfData.path("token").asText())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"insuranceGoals":"Family cover","preferredTermMonths":60,"preferredPolicyType":"HEALTH"}
                        """));
    }
}
