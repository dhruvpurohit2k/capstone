package com.accenture.dhruv.healthdekho.policy.service;

import com.accenture.dhruv.healthdekho.customer.model.Customer;
import com.accenture.dhruv.healthdekho.customer.repository.CustomerRepository;
import com.accenture.dhruv.healthdekho.exception.ApiException;
import com.accenture.dhruv.healthdekho.exception.PolicyEligibilityException;
import com.accenture.dhruv.healthdekho.policy.dto.PolicyRegistrationRequest;
import com.accenture.dhruv.healthdekho.policy.model.CustomerPolicy;
import com.accenture.dhruv.healthdekho.policy.repository.CustomerPolicyRepository;
import com.accenture.dhruv.healthdekho.premium.model.PremiumInstallment;
import com.accenture.dhruv.healthdekho.premium.repository.PremiumInstallmentRepository;
import com.accenture.dhruv.healthdekho.product.model.InsuranceProduct;
import com.accenture.dhruv.healthdekho.product.model.PremiumFrequency;
import com.accenture.dhruv.healthdekho.product.repository.InsuranceProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.util.ReflectionTestUtils.setField;

class PolicyRegistrationServiceTests {

    private static final LocalDate START = LocalDate.now().plusYears(1).withMonth(1).withDayOfMonth(31);
    private static final BigDecimal PREMIUM = new BigDecimal("125.00");
    private static final BigDecimal SUM_INSURED = new BigDecimal("50000.00");

    private final CustomerRepository customers = mock();
    private final InsuranceProductRepository products = mock();
    private final CustomerPolicyRepository policies = mock();
    private final PremiumInstallmentRepository installments = mock();
    private final PolicyRegistrationService service = new PolicyRegistrationService(customers, products, policies, installments);
    private final Customer customer = new Customer();
    private final InsuranceProduct product = new InsuranceProduct();

    @BeforeEach
    void configureAvailableProduct() {
        setField(customer, "id", 42L);
        customer.setDateOfBirth(LocalDate.of(1990, 4, 12));
        customer.setFullName("Example Customer");
        customer.setAddress("Pune");
        setField(product, "id", 18L);
        product.setActive(true);
        product.setMinEntryAge(18);
        product.setMaxEntryAge(80);
        product.setPolicyName("Example Plan");
        product.setTermYears(1);
        product.setPremiumFrequency(PremiumFrequency.MONTHLY);
        product.setPremiumAmount(PREMIUM);
        product.setSumInsured(SUM_INSURED);
        when(customers.findById(42L)).thenReturn(Optional.of(customer));
        when(products.findById(18L)).thenReturn(Optional.of(product));
    }

    @ParameterizedTest
    @CsvSource({"MONTHLY, 12", "QUARTERLY, 4", "HALF_YEARLY, 2", "YEARLY, 1"})
    void quotesTheCorrectInstallmentCountForEachFrequency(PremiumFrequency frequency, int count) {
        product.setPremiumFrequency(frequency);

        var quote = service.preview(42L, new PolicyRegistrationRequest(18L, START));

        assertThat(quote.installmentCount()).isEqualTo(count);
        assertThat(quote.maturityDate()).isEqualTo(START.plusYears(1));
        assertThat(quote.totalPremiumPayable()).isEqualByComparingTo(PREMIUM.multiply(BigDecimal.valueOf(count)));
        assertThat(quote.customerName()).isEqualTo("Example Customer");
        assertThat(quote.address()).isEqualTo("Pune");
        verifyNoInteractions(installments);
    }

    @Test
    void registrationBuildsTheInstallmentScheduleFromTheOriginalStartDate() {
        var request = new PolicyRegistrationRequest(18L, START);
        var policy = new CustomerPolicy();
        setField(policy, "id", 205L);
        policy.setPolicyNumber("HDP-" + START.getYear() + "-205");
        policy.setPremiumAmount(PREMIUM);
        policy.setStatus("ACTIVE");
        when(policies.insertRegisteredPolicy("HDP-" + START.getYear() + "-", 42L, 18L, START, START.plusYears(1), 1,
                "MONTHLY", PREMIUM, SUM_INSURED, new BigDecimal("1500.00"))).thenReturn(Optional.of(205L));
        when(policies.getReferenceById(205L)).thenReturn(policy);

        var response = service.register(42L, request);

        assertThat(response.policyNumber()).isEqualTo("HDP-" + START.getYear() + "-205");
        assertThat(response.status()).isEqualTo("ACTIVE");
        var captured = ArgumentCaptor.<Iterable<PremiumInstallment>>captor();
        verify(installments).saveAll(captured.capture());
        assertThat(captured.getValue()).hasSize(12).allSatisfy(installment -> {
            int index = installment.getInstallmentNumber() - 1;
            assertThat(installment.getPolicy()).isSameAs(policy);
            assertThat(installment.getScheduledAmount()).isEqualByComparingTo(PREMIUM);
            assertThat(installment.getDueDate()).isEqualTo(START.plusMonths(index));
            assertThat(installment.getGracePeriodEndDate()).isEqualTo(START.plusMonths(index).plusMonths(1));
        });
        assertThat(captured.getValue()).extracting(PremiumInstallment::getInstallmentNumber)
                .containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12);
    }

    @Test
    void defaultsToTodayWhenNoStartDateIsProvided() {
        assertThat(service.preview(42L, new PolicyRegistrationRequest(18L, null)).startDate())
                .isEqualTo(LocalDate.now());
    }

    @Test
    void rejectsMissingCustomerOrProduct() {
        assertStatus(() -> service.preview(999L, new PolicyRegistrationRequest(18L, START)), HttpStatus.UNAUTHORIZED);
        assertStatus(() -> service.preview(42L, new PolicyRegistrationRequest(999L, START)), HttpStatus.NOT_FOUND);
    }

    @Test
    void rejectsInactiveOrAgeIneligibleProducts() {
        product.setActive(false);
        assertStatus(() -> service.preview(42L, new PolicyRegistrationRequest(18L, START)), HttpStatus.BAD_REQUEST);
        product.setActive(true);
        product.setMinEntryAge(55);
        assertThatThrownBy(() -> service.preview(42L, new PolicyRegistrationRequest(18L, START)))
                .isInstanceOf(PolicyEligibilityException.class);
    }

    @Test
    void rejectsDuplicateBeforeQuoteAndWhenTheInsertLosesToAnotherRequest() {
        var request = new PolicyRegistrationRequest(18L, START);
        when(policies.existsForCustomerAndProduct(42L, 18L)).thenReturn(true, false);

        assertStatus(() -> service.preview(42L, request), HttpStatus.CONFLICT);
        assertStatus(() -> service.register(42L, request), HttpStatus.CONFLICT);
        verifyNoInteractions(installments);
    }

    @Test
    void rejectsStartBeforeBirth() {
        assertStatus(() -> service.preview(42L, new PolicyRegistrationRequest(18L, LocalDate.of(1989, 1, 1))),
                HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsPastPolicyStartDate() {
        LocalDate pastDate = LocalDate.now().minusDays(1);

        assertThatThrownBy(() -> service.preview(42L, new PolicyRegistrationRequest(18L, pastDate)))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.status()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(error.getMessage()).isEqualTo("Policy start date cannot be in the past");
                });
        assertThatThrownBy(() -> service.register(42L, new PolicyRegistrationRequest(18L, pastDate)))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.status()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(error.getMessage()).isEqualTo("Policy start date cannot be in the past");
                });
    }

    @Test
    void allowsPolicyStartDateToday() {
        assertThat(service.preview(42L, new PolicyRegistrationRequest(18L, LocalDate.now())).startDate())
                .isEqualTo(LocalDate.now());
    }

    @Test
    void rejectsMissingOrFutureBirthDate() {
        var request = new PolicyRegistrationRequest(18L, START);
        customer.setDateOfBirth(null);
        assertBadRequest(request, "Customer date of birth must be valid");

        customer.setDateOfBirth(LocalDate.now().plusDays(1));
        assertBadRequest(request, "Customer date of birth must be valid");
    }

    @Test
    void rejectsStartDateBeyondSupportedYear() {
        assertBadRequest(new PolicyRegistrationRequest(18L, LocalDate.of(10_000, 1, 1)),
                "Policy start date is outside the supported range");
    }

    @ParameterizedTest
    @CsvSource({"0, 125.00, 50000.00", "1, 0.00, 50000.00", "1, 125.00, 0.00"})
    void rejectsNonPositiveTermPremiumAndCoverage(int term, BigDecimal premium, BigDecimal sumInsured) {
        product.setTermYears(term);
        product.setPremiumAmount(premium);
        product.setSumInsured(sumInsured);

        assertBadRequest(new PolicyRegistrationRequest(18L, START),
                "Product term, premium and sum insured must be positive");
    }

    @Test
    void rejectsMaturityDateBeyondSupportedYear() {
        product.setTermYears(10_000 - START.getYear());

        assertBadRequest(new PolicyRegistrationRequest(18L, START), "Policy dates are outside the supported range");
    }

    @Test
    void rejectsTotalPremiumThatExceedsDatabasePrecision() {
        product.setPremiumAmount(new BigDecimal("9999999999999.99"));

        assertBadRequest(new PolicyRegistrationRequest(18L, START), "Total premium exceeds the supported amount");
    }

    private void assertBadRequest(PolicyRegistrationRequest request, String message) {
        assertThatThrownBy(() -> service.preview(42L, request))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.status()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(error).hasMessage(message);
                });
        verifyNoInteractions(installments);
    }

    private static void assertStatus(Runnable call, HttpStatus expected) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ApiException.class,
                error -> assertThat(error.status()).isEqualTo(expected));
    }
}
