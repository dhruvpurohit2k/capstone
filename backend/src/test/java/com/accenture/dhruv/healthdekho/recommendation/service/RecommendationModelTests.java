package com.accenture.dhruv.healthdekho.recommendation.service;

import com.accenture.dhruv.healthdekho.exception.ApiException;
import com.accenture.dhruv.healthdekho.policy.dto.AvailablePolicyResponse;
import com.accenture.dhruv.healthdekho.product.model.PremiumFrequency;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import software.amazon.awssdk.core.exception.SdkClientException;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RecommendationModelTests {

    private final ObjectProvider<ChatModel> models = mock();
    private final ChatModel chat = mock();
    private final RecommendationModel recommendationModel =
            new RecommendationModel(models, new ObjectMapper(), "bedrock-model");

    @Test
    void sendsCustomerPreferencesAndCatalogAndReadsTheRecommendation() {
        when(models.getIfAvailable()).thenReturn(chat);
        when(chat.call(any(Prompt.class))).thenReturn(reply("""
                {"recommendations":[{"productId":42,"reason":"Covers family health expenses.",
                  "suitabilityDescription":"Fits the requested five-year term."}]}
                """));
        var product = new AvailablePolicyResponse(42L, "HEALTH42", "Family Plan", "HEALTH", 5,
                new BigDecimal("500000.00"), PremiumFrequency.MONTHLY, new BigDecimal("400.00"));

        var choices = recommendationModel.recommend(30, "Family cover", 60, "HEALTH", List.of(product));

        assertThat(choices).containsExactly(new RecommendationModel.Choice(
                42L, "Covers family health expenses.", "Fits the requested five-year term."));
        var prompt = ArgumentCaptor.forClass(Prompt.class);
        verify(chat).call(prompt.capture());
        assertThat(prompt.getValue().getUserMessage().getText())
                .contains("Family cover", "\"age\":30", "\"preferredTermMonths\":60", "\"preferredPolicyType\":\"HEALTH\"",
                        "\"productId\":42", "\"productCode\":\"HEALTH42\"", "\"termYears\":5");
    }

    @Test
    void acceptsAnEmptyRecommendationList() {
        when(models.getIfAvailable()).thenReturn(chat);
        when(chat.call(any(Prompt.class))).thenReturn(reply("""
                {"recommendations":[]}
                """));

        assertThat(recommendationModel.recommend(30, "Family cover", 12, "HEALTH", List.of())).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"not valid JSON", "{}", "{", "null"})
    void returnsServiceUnavailableWhenTheModelResponseCannotBeUsed(String response) {
        when(models.getIfAvailable()).thenReturn(chat);
        when(chat.call(any(Prompt.class))).thenReturn(reply(response));

        assertUnavailable();
    }

    @Test
    void returnsServiceUnavailableWhenNoModelIsEnabled() {
        assertUnavailable();
    }

    @Test
    void returnsServiceUnavailableWhenModelInitializationFails() {
        when(models.getIfAvailable()).thenThrow(new BeanCreationException("Bedrock configuration is invalid"));

        assertUnavailable();
    }

    @Test
    void returnsServiceUnavailableWhenBedrockCannotBeReached() {
        when(models.getIfAvailable()).thenReturn(chat);
        when(chat.call(any(Prompt.class))).thenThrow(SdkClientException.create("Connection failed"));

        assertUnavailable();
        verify(chat).call(any(Prompt.class));
    }

    @Test
    void storesTheModelIdentifierFromALongBedrockArn() {
        String identifier = "global.anthropic.claude-haiku-4-5-20251001-v1:0";
        String arn = "arn:aws:bedrock:ap-south-1:123456789012:inference-profile/" + identifier;
        var model = new RecommendationModel(models, new ObjectMapper(), arn);

        assertThat(model.auditModelName()).isEqualTo(identifier);
    }

    private static ChatResponse reply(String json) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(json))));
    }

    private void assertUnavailable() {
        var error = assertThrows(ApiException.class,
                () -> recommendationModel.recommend(30, "Family cover", 12, "HEALTH", List.of()));

        assertThat(error.status()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(error.getMessage()).contains("Please try again later");
    }

    @Test
void returnsServiceUnavailableWhenModelIdIsBlank() {
    var model = new RecommendationModel(
            models,
            new ObjectMapper(),
            ""
    );

    var error = assertThrows(
            ApiException.class,
            () -> model.recommend(
                    30,
                    "Family cover",
                    12,
                    "HEALTH",
                    List.of()
            )
    );

    assertThat(error.status()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
}
@Test
void extractsJsonWhenResponseContainsAdditionalText() {
    when(models.getIfAvailable()).thenReturn(chat);

    when(chat.call(any(Prompt.class))).thenReturn(reply("""
            Here are the recommendations:

            {
              "recommendations":[
                {
                  "productId":42,
                  "reason":"Good fit",
                  "suitabilityDescription":"Matches requirements"
                }
              ]
            }

            End of response.
            """));

    var choices = recommendationModel.recommend(
            30,
            "Family cover",
            12,
            "HEALTH",
            List.of()
    );

    assertThat(choices).hasSize(1);
    assertThat(choices.getFirst().productId()).isEqualTo(42L);
}

@Test
void acceptsMarkdownWrappedJson() {
    when(models.getIfAvailable()).thenReturn(chat);

    when(chat.call(any(Prompt.class))).thenReturn(reply("""
            ```json
            {
              "recommendations":[
                {
                  "productId":42,
                  "reason":"Good fit",
                  "suitabilityDescription":"Matches requirements"
                }
              ]
            }
            ```
            """));

    var choices = recommendationModel.recommend(
            30,
            "Family cover",
            12,
            "HEALTH",
            List.of()
    );

    assertThat(choices).hasSize(1);
}


@Test
void returnsServiceUnavailableWhenPromptExecutionThrowsRuntimeException() {
    when(models.getIfAvailable()).thenReturn(chat);

    when(chat.call(any(Prompt.class)))
            .thenThrow(new RuntimeException("boom"));

    assertUnavailable();
}

@Test
void returnsServiceUnavailableWhenResponseIsOnlyTextWithoutJson() {
    when(models.getIfAvailable()).thenReturn(chat);

    when(chat.call(any(Prompt.class)))
            .thenReturn(reply("hello world"));

    assertUnavailable();
}
}
