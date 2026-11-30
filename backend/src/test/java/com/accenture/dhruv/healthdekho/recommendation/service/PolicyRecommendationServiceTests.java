package com.accenture.dhruv.healthdekho.recommendation.service;

import com.accenture.dhruv.healthdekho.customer.model.Customer;
import com.accenture.dhruv.healthdekho.customer.repository.CustomerRepository;
import com.accenture.dhruv.healthdekho.exception.ApiException;
import com.accenture.dhruv.healthdekho.product.model.InsuranceProduct;
import com.accenture.dhruv.healthdekho.product.model.PremiumFrequency;
import com.accenture.dhruv.healthdekho.product.repository.InsuranceProductRepository;
import com.accenture.dhruv.healthdekho.recommendation.dto.RecommendationRequest;
import com.accenture.dhruv.healthdekho.recommendation.dto.RecommendedPolicy;
import com.accenture.dhruv.healthdekho.recommendation.model.PolicyRecommendation;
import com.accenture.dhruv.healthdekho.recommendation.repository.PolicyRecommendationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.util.ReflectionTestUtils.setField;

class PolicyRecommendationServiceTests {

    private static final long CUSTOMER_ID = 42L;
    private static final String GOALS = "Family cover";
    private static final RecommendationRequest GOAL_REQUEST = new RecommendationRequest(null, GOALS, null, null);

    private final CustomerRepository customers = mock();
    private final InsuranceProductRepository products = mock();
    private final PolicyRecommendationRepository recommendations = mock();
    private final RecommendationModel model = mock();
    private final PlatformTransactionManager transactionManager = mock();
    private final PolicyRecommendationService service = new PolicyRecommendationService(
            customers, products, recommendations, model, new TransactionTemplate(transactionManager));
    private final LocalDate birthDate = LocalDate.now().minusYears(34);

    @BeforeEach
    void configureCustomer() {
        var customer = new Customer();
        setField(customer, "id", CUSTOMER_ID);
        customer.setDateOfBirth(birthDate);
        when(customers.findById(CUSTOMER_ID)).thenReturn(Optional.of(customer));
    }

    @Test
    void requiresAtLeastOnePreferenceAndTheAccountDateOfBirth() {
        var noPreferences = new RecommendationRequest(null, " ", null, null);
        var mismatchedDate = new RecommendationRequest(birthDate.plusDays(1), GOALS, null, null);

        assertThatThrownBy(() -> service.recommend(CUSTOMER_ID, noPreferences))
                .isInstanceOfSatisfying(ApiException.class, error -> assertThat(error.status()).isEqualTo(HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> service.recommend(CUSTOMER_ID, mismatchedDate))
                .hasMessageContaining("date of birth");
        assertThatThrownBy(() -> service.recommend(999L, GOAL_REQUEST))
                .isInstanceOfSatisfying(ApiException.class, error -> assertThat(error.status()).isEqualTo(HttpStatus.UNAUTHORIZED));
        verifyNoInteractions(model, recommendations);
    }

    @Test
    void skipsTheProviderWhenNoProductMeetsTheEntryAge() {
        var ineligible = product(1L);
        ineligible.setMinEntryAge(55);
        when(products.findAvailableForCustomer(CUSTOMER_ID)).thenReturn(List.of(ineligible));

        assertThat(service.recommend(CUSTOMER_ID, GOAL_REQUEST).recommendations()).isEmpty();
        verifyNoInteractions(model, recommendations, transactionManager);
    }

    @Test
    void acceptsPolicyTypeAsTheOnlyPreference() {
        var request = new RecommendationRequest(null, null, null, "HEALTH");
        when(products.findAvailableForCustomer(CUSTOMER_ID)).thenReturn(List.of(product(1L)));
        when(model.recommend(eq(34), eq(null), eq(null), eq("HEALTH"), anyList())).thenReturn(List.of());

        assertThat(service.recommend(CUSTOMER_ID, request).recommendations()).isEmpty();

        verify(model).recommend(eq(34), eq(null), eq(null), eq("HEALTH"), anyList());
    }

    @Test
    void acceptsSuppliedBirthDateWhenItMatchesTheAccount() {
        var request = new RecommendationRequest(birthDate, null, null, null);
        when(products.findAvailableForCustomer(CUSTOMER_ID)).thenReturn(List.of());

        assertThat(service.recommend(CUSTOMER_ID, request).recommendations()).isEmpty();

        verify(products).findAvailableForCustomer(CUSTOMER_ID);
    }

    @Test
    void rejectsFutureBirthDateOnTheAccountBeforeFetchingProducts() {
        var customer = new Customer();
        customer.setDateOfBirth(LocalDate.now().plusDays(1));
        when(customers.findById(CUSTOMER_ID)).thenReturn(Optional.of(customer));

        assertThatThrownBy(() -> service.recommend(CUSTOMER_ID, GOAL_REQUEST))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.status()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(error).hasMessage("Use the date of birth on your account");
                });
        verifyNoInteractions(products, model, recommendations);
    }

    @Test
    void returnsAnEmptyResultWhenTheProviderHasNoRecommendations() {
        when(products.findAvailableForCustomer(CUSTOMER_ID)).thenReturn(List.of(product(1L)));
        when(model.recommend(eq(34), eq(GOALS), eq(null), eq(null), anyList())).thenReturn(List.of());

        assertThat(service.recommend(CUSTOMER_ID, GOAL_REQUEST).recommendations()).isEmpty();
        verifyNoInteractions(recommendations, transactionManager);
    }

    @Test
    void ignoresInvalidChoicesAndCapsResultsAtFiveEligibleProducts() {
        var offered = LongStream.rangeClosed(1, 7).mapToObj(this::product).toList();
        var stillAvailable = LongStream.rangeClosed(1, 6).mapToObj(this::product).toList();
        when(products.findAvailableForCustomer(CUSTOMER_ID)).thenReturn(offered, stillAvailable);
        var choices = new ArrayList<>(Arrays.asList(
                null,
                new RecommendationModel.Choice(null, "Reason", "Fit"),
                new RecommendationModel.Choice(2L, " ", "Fit"),
                new RecommendationModel.Choice(2L, "A".repeat(601), "Fit"),
                new RecommendationModel.Choice(2L, "Reason", ""),
                new RecommendationModel.Choice(2L, "Reason", "A".repeat(301)),
                new RecommendationModel.Choice(7L, "No longer available", "Fit")));
        LongStream.rangeClosed(1, 6)
                .mapToObj(id -> new RecommendationModel.Choice(id, " Cover from ₹500. ", " Premium under ₹600. "))
                .forEach(choices::add);
        when(model.recommend(eq(34), eq(GOALS), eq(null), eq(null), anyList())).thenReturn(choices);
        when(model.auditModelName()).thenReturn("fixture-model");
        when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        when(recommendations.save(any(PolicyRecommendation.class))).thenAnswer(call -> {
            PolicyRecommendation row = call.getArgument(0);
            setField(row, "id", 100L + row.getProduct().getId());
            return row;
        });

        var result = service.recommend(CUSTOMER_ID, GOAL_REQUEST);

        assertThat(result.recommendations()).extracting(RecommendedPolicy::productId)
                .containsExactly(1L, 2L, 3L, 4L, 5L);
        assertThat(result.recommendations().getFirst().reason()).isEqualTo("Cover from Rs.500.");
        assertThat(result.recommendations().getFirst().suitabilityDescription()).isEqualTo("Premium under Rs.600.");
        verify(recommendations, times(5)).save(any(PolicyRecommendation.class));
    }

    private InsuranceProduct product(long id) {
        var product = new InsuranceProduct();
        setField(product, "id", id);
        product.setProductCode("PLAN" + id);
        product.setPolicyName("Example Plan");
        product.setPolicyType("HEALTH");
        product.setTermYears(1);
        product.setMinEntryAge(18);
        product.setMaxEntryAge(65);
        product.setPremiumFrequency(PremiumFrequency.YEARLY);
        product.setPremiumAmount(new BigDecimal("500.00"));
        product.setSumInsured(new BigDecimal("50000.00"));
        return product;
    }
}
