package com.accenture.dhruv.healthdekho.premium.repository;

import com.accenture.dhruv.healthdekho.premium.model.PaymentStatus;
import com.accenture.dhruv.healthdekho.premium.model.PremiumInstallment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PremiumInstallmentRepository extends JpaRepository<PremiumInstallment, Long> {

    @Query("""
            select installment from PremiumInstallment installment
            join fetch installment.policy policy
            where policy.customer.id = :customerId
              and (installment.paymentStatus in :statuses or installment.paymentStatus is null)
              and coalesce(installment.paidAmount, 0) <
                  installment.scheduledAmount + coalesce(installment.assessedPenaltyAmount, 0)
            order by installment.dueDate, installment.id
            """)
    List<PremiumInstallment> findOpenForCustomer(@Param("customerId") long customerId,
                                                 @Param("statuses") List<PaymentStatus> statuses);

    @Query("""
            select installment from PremiumInstallment installment
            where installment.policy.id = :policyId
            """)
    List<PremiumInstallment> findByPolicyId(@Param("policyId") long policyId);
}
