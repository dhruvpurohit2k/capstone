package com.accenture.dhruv.healthdekho.premium.repository;

import com.accenture.dhruv.healthdekho.premium.model.PremiumPayment;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface PremiumPaymentRepository extends Repository<PremiumPayment, Long> {

    @Query("""
            select payment from PremiumPayment payment
            join fetch payment.installment installment
            join fetch installment.policy policy
            where policy.customer.id = :customerId
            order by payment.paymentDate desc, payment.id desc
            """)
    List<PremiumPayment> findByCustomerId(@Param("customerId") long customerId);

    @Query("""
            select payment.installment.id as installmentId, sum(payment.premiumPaid) as premiumPaid
            from PremiumPayment payment
            where payment.installment.policy.id = :policyId
            group by payment.installment.id
            """)
    List<InstallmentPremium> sumPremiumByInstallment(@Param("policyId") long policyId);

    interface InstallmentPremium {
        Long getInstallmentId();
        BigDecimal getPremiumPaid();
    }
}
