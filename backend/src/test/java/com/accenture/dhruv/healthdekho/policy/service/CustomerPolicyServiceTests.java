package com.accenture.dhruv.healthdekho.policy.service;

import com.accenture.dhruv.healthdekho.customer.model.Customer;
import com.accenture.dhruv.healthdekho.customer.repository.CustomerRepository;
import com.accenture.dhruv.healthdekho.exception.ApiException;
import com.accenture.dhruv.healthdekho.policy.dto.DueInstallmentResponse;
import com.accenture.dhruv.healthdekho.policy.model.CustomerPolicy;
import com.accenture.dhruv.healthdekho.policy.repository.CustomerPolicyRepository;
import com.accenture.dhruv.healthdekho.premium.model.PaymentStatus;
import com.accenture.dhruv.healthdekho.premium.model.PremiumInstallment;
import com.accenture.dhruv.healthdekho.premium.repository.PremiumInstallmentRepository;
import com.accenture.dhruv.healthdekho.premium.service.PremiumPaymentService;
import com.accenture.dhruv.healthdekho.product.model.InsuranceProduct;
import com.accenture.dhruv.healthdekho.product.model.PremiumFrequency;
import com.accenture.dhruv.healthdekho.product.repository.InsuranceProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.util.ReflectionTestUtils.setField;

class CustomerPolicyServiceTests {

    private static final long CUSTOMER_ID = 42L;
    private static final long POLICY_ID = 111L;
    private static final LocalDate TODAY = LocalDate.of(2027, 3, 1);
    private static final List<PaymentStatus> OPEN = List.of(PaymentStatus.PENDING, PaymentStatus.PARTIALLY_PAID,
            PaymentStatus.OVERDUE);

    private final CustomerPolicyRepository policies = mock();
    private final InsuranceProductRepository products = mock();
    private final CustomerRepository customers = mock();
    private final PremiumInstallmentRepository installments = mock();
    private final PremiumPaymentService payments = mock();
    private final CustomerPolicyService service = new CustomerPolicyService(policies, products, customers, installments, payments);
    private final CustomerPolicy policy = new CustomerPolicy();
    private final InsuranceProduct product = new InsuranceProduct();

    @BeforeEach
    void configurePolicy() {
        setField(product, "id", 18L);
        product.setProductCode("HEALTH001");
        product.setPolicyName("Example Health Plan");
        product.setPolicyType("HEALTH");
        product.setTermYears(2);
        product.setPremiumFrequency(PremiumFrequency.QUARTERLY);
        product.setPremiumAmount(new BigDecimal("100.00"));
        product.setSumInsured(new BigDecimal("50000.00"));
        setField(policy, "id", POLICY_ID);
        policy.setPolicyNumber("HDP-2027-111");
        policy.setProduct(product);
        policy.setTermYears(1);
        policy.setStartDate(TODAY.minusMonths(3));
        policy.setMaturityDate(TODAY.plusMonths(9));
        policy.setPremiumFrequency(PremiumFrequency.QUARTERLY);
        policy.setPremiumAmount(product.getPremiumAmount());
        policy.setSumInsured(product.getSumInsured());
        policy.setTotalPremiumPayable(new BigDecimal("400.00"));
        policy.setStatus("ACTIVE");
    }

    @Test
    void displaysPurchasedTermsAndCatalogTermsSeparately() {
        when(policies.findByCustomerId(CUSTOMER_ID)).thenReturn(List.of(policy));
        when(customers.findById(CUSTOMER_ID)).thenReturn(Optional.of(new Customer()));
        when(products.findAvailableForCustomer(CUSTOMER_ID)).thenReturn(List.of(product));

        assertThat(service.findSubscribed(CUSTOMER_ID)).singleElement().satisfies(row -> {
            assertThat(row.policyNumber()).isEqualTo(policy.getPolicyNumber());
            assertThat(row.termYears()).isEqualTo(1);
            assertThat(row.status()).isEqualTo("ACTIVE");
        });
        assertThat(service.findAvailable(CUSTOMER_ID)).singleElement().satisfies(row -> {
            assertThat(row.productCode()).isEqualTo(product.getProductCode());
            assertThat(row.termYears()).isEqualTo(2);
        });
    }

    @Test
    void sumsOnlyDueAmountsAndReturnsTheNextDueDate() {
        var late = installment(1, TODAY.minusMonths(2), PaymentStatus.OVERDUE, "20.00", "0.00");
        var dueToday = installment(2, TODAY, PaymentStatus.PARTIALLY_PAID, "30.00", "5.00");
        var future = installment(3, TODAY.plusDays(4), PaymentStatus.PENDING, "0.00", "0.00");
        when(installments.findOpenForCustomer(CUSTOMER_ID, OPEN)).thenReturn(List.of(late, dueToday, future));

        assertThat(service.sumDue(CUSTOMER_ID, TODAY).totalAmountDue()).isEqualByComparingTo("163.00");
        assertThat(service.findUpcoming(CUSTOMER_ID, TODAY)).extracting(DueInstallmentResponse::installmentId)
                .containsExactly(2L);
        assertThat(service.findDue(CUSTOMER_ID, TODAY).getFirst().penaltyAmount()).isEqualByComparingTo("8.00");
        assertThat(service.findUpcoming(999L, TODAY)).isEmpty();
    }

    @Test
    void calculatesStatusUsingRecordedPrincipalAndOnlyPastDueInstallments() {
        var paid = installment(1, TODAY.minusMonths(3), PaymentStatus.PAID, "110.00", "10.00");
        var late = installment(2, TODAY.minusMonths(2), PaymentStatus.OVERDUE, "20.00", "0.00");
        var dueToday = installment(3, TODAY, PaymentStatus.PARTIALLY_PAID, "30.00", "5.00");
        var future = installment(4, TODAY.plusDays(4), PaymentStatus.PENDING, "0.00", "0.00");
        when(policies.findOwnedPolicy(CUSTOMER_ID, POLICY_ID)).thenReturn(Optional.of(policy));
        when(payments.findPremiumPaidByInstallment(POLICY_ID)).thenReturn(Map.of(1L, new BigDecimal("100.00")));
        when(installments.findByPolicyId(POLICY_ID)).thenReturn(List.of(paid, late, dueToday, future));

        var status = service.findStatus(CUSTOMER_ID, POLICY_ID, TODAY);

        assertThat(status.totalPaid()).isEqualByComparingTo("160.00");
        assertThat(status.remainingPremium()).isEqualByComparingTo("250.00");
        assertThat(status.outstandingBalance()).isEqualByComparingTo("263.00");
        assertThat(status.amountDue()).isEqualByComparingTo("163.00");
        assertThat(status.overdueAmount()).isEqualByComparingTo("88.00");
    }

    @Test
    void retainsAssessedPenaltyAndExcludesSettledInstallmentFromAmountDue() {
        var late = installment(1, TODAY.minusMonths(2), PaymentStatus.OVERDUE, "20.00", "7.00");
        var settled = installment(2, TODAY.minusMonths(2), PaymentStatus.PARTIALLY_PAID, "100.00", "0.00");
        when(policies.findOwnedPolicy(CUSTOMER_ID, POLICY_ID)).thenReturn(Optional.of(policy));
        when(installments.findByPolicyId(POLICY_ID)).thenReturn(List.of(late, settled));

        var status = service.findStatus(CUSTOMER_ID, POLICY_ID, TODAY);

        assertThat(status.amountDue()).isEqualByComparingTo("87.00");
        assertThat(status.overdueAmount()).isEqualByComparingTo("87.00");
        assertThat(status.outstandingBalance()).isEqualByComparingTo("287.00");
    }

    @Test
    void rejectsRequestsForMissingCustomersAndPolicies() {
        assertThatThrownBy(() -> service.findAvailable(999L)).isInstanceOfSatisfying(ApiException.class,
                error -> assertThat(error.status()).isEqualTo(HttpStatus.UNAUTHORIZED));
        assertThatThrownBy(() -> service.findStatus(CUSTOMER_ID, 999L, TODAY)).isInstanceOfSatisfying(ApiException.class,
                error -> assertThat(error.status()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    private PremiumInstallment installment(int number, LocalDate due, PaymentStatus status, String paid, String penalty) {
        var installment = new PremiumInstallment();
        setField(installment, "id", (long) number);
        installment.setPolicy(policy);
        installment.setInstallmentNumber(number);
        installment.setScheduledAmount(policy.getPremiumAmount());
        installment.setDueDate(due);
        installment.setGracePeriodEndDate(due.plusMonths(1));
        installment.setPaymentStatus(status);
        installment.setPaidAmount(new BigDecimal(paid));
        installment.setAssessedPenaltyAmount(new BigDecimal(penalty));
        return installment;
    }
}
