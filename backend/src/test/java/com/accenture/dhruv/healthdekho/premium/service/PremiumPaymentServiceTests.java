package com.accenture.dhruv.healthdekho.premium.service;

import com.accenture.dhruv.healthdekho.policy.model.CustomerPolicy;
import com.accenture.dhruv.healthdekho.premium.model.PremiumInstallment;
import com.accenture.dhruv.healthdekho.premium.model.PremiumPayment;
import com.accenture.dhruv.healthdekho.premium.repository.PremiumPaymentRepository;
import com.accenture.dhruv.healthdekho.premium.repository.PremiumPaymentRepository.InstallmentPremium;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.util.ReflectionTestUtils.setField;

class PremiumPaymentServiceTests {

    private final PremiumPaymentRepository repository = mock();
    private final PremiumPaymentService service = new PremiumPaymentService(repository);

    @Test
    void historyKeepsReceiptAndSeparatesPremiumAndPenalty() {
        var policy = new CustomerPolicy();
        policy.setPolicyNumber("HDP-2027-111");
        var installment = new PremiumInstallment();
        setField(installment, "id", 20L);
        installment.setInstallmentNumber(2);
        installment.setPolicy(policy);
        var payment = mock(PremiumPayment.class);
        when(payment.getId()).thenReturn(10L);
        when(payment.getInstallment()).thenReturn(installment);
        when(payment.getReceiptNumber()).thenReturn("REC-10");
        when(payment.getPaymentDate()).thenReturn(LocalDate.of(2027, 2, 4));
        when(payment.getPremiumPaid()).thenReturn(new BigDecimal("120.00"));
        when(payment.getPenaltyPaid()).thenReturn(new BigDecimal("5.00"));
        when(repository.findByCustomerId(42L)).thenReturn(List.of(payment));

        assertThat(service.findHistory(42L)).singleElement().satisfies(receipt -> {
            assertThat(receipt.receiptNumber()).isEqualTo("REC-10");
            assertThat(receipt.policyNumber()).isEqualTo("HDP-2027-111");
            assertThat(receipt.installmentId()).isEqualTo(20L);
            assertThat(receipt.installmentNumber()).isEqualTo(2);
            assertThat(receipt.premiumPaid()).isEqualByComparingTo("120.00");
            assertThat(receipt.penaltyPaid()).isEqualByComparingTo("5.00");
        });
    }

    @Test
    void returnsRecordedPrincipalByInstallment() {
        var principal = mock(InstallmentPremium.class);
        when(principal.getInstallmentId()).thenReturn(20L);
        when(principal.getPremiumPaid()).thenReturn(new BigDecimal("120.00"));
        when(repository.sumPremiumByInstallment(111L)).thenReturn(List.of(principal));

        assertThat(service.findPremiumPaidByInstallment(111L)).containsOnlyKeys(20L);
        assertThat(service.findPremiumPaidByInstallment(111L).get(20L)).isEqualByComparingTo("120.00");
    }
}
