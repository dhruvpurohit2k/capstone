package com.accenture.dhruv.healthdekho.policy.repository;

import com.accenture.dhruv.healthdekho.policy.model.CustomerPolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface CustomerPolicyRepository extends JpaRepository<CustomerPolicy, Long> {

    @Query("""
            select policy from CustomerPolicy policy
            join fetch policy.product
            where policy.customer.id = :customerId
            order by policy.id
            """)
    List<CustomerPolicy> findByCustomerId(@Param("customerId") long customerId);

    @Query("""
            select count(policy) > 0 from CustomerPolicy policy
            where policy.customer.id = :customerId and policy.product.id = :productId
            """)
    boolean existsForCustomerAndProduct(@Param("customerId") long customerId, @Param("productId") long productId);

    @Query("""
            select policy from CustomerPolicy policy
            join fetch policy.product
            where policy.id = :policyId and policy.customer.id = :customerId
            """)
    Optional<CustomerPolicy> findOwnedPolicy(@Param("customerId") long customerId, @Param("policyId") long policyId);

    @Query(value = """
            with next_policy as (
                select nextval(pg_get_serial_sequence('customer_policies', 'policy_id')) as id
            )
            insert into customer_policies (policy_id, policy_number, customer_id, product_id, policy_start_date,
                policy_maturity_date, policy_term_years, premium_frequency, premium_amount, sum_insured,
                total_premium_payable, policy_status)
            overriding system value
            select id, concat(:numberPrefix, id), :customerId, :productId, :startDate, :maturityDate, :termYears,
                :frequency, :premiumAmount, :sumInsured, :totalPremium, 'ACTIVE'
            from next_policy
            on conflict (customer_id, product_id) do nothing
            returning policy_id
            """, nativeQuery = true)
    Optional<Long> insertRegisteredPolicy(@Param("numberPrefix") String numberPrefix,
                                          @Param("customerId") long customerId, @Param("productId") long productId,
                                          @Param("startDate") LocalDate startDate, @Param("maturityDate") LocalDate maturityDate,
                                          @Param("termYears") int termYears,
                                          @Param("frequency") String frequency, @Param("premiumAmount") BigDecimal premiumAmount,
                                          @Param("sumInsured") BigDecimal sumInsured, @Param("totalPremium") BigDecimal totalPremium);
}
