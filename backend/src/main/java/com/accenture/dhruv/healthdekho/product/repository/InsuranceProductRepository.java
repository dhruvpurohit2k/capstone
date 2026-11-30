package com.accenture.dhruv.healthdekho.product.repository;

import com.accenture.dhruv.healthdekho.product.model.InsuranceProduct;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface InsuranceProductRepository extends JpaRepository<InsuranceProduct, Long> {

    @Query("""
            select product from InsuranceProduct product
            where product.active = true and not exists (
            select 1 from CustomerPolicy policy
            where policy.customer.id = :customerId and policy.product = product
            )
            order by product.id
            """)
    List<InsuranceProduct> findAvailableForCustomer(@Param("customerId") long customerId);
}
