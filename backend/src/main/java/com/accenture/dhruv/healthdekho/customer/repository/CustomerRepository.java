package com.accenture.dhruv.healthdekho.customer.repository;

import com.accenture.dhruv.healthdekho.customer.model.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    @Query(value = """
            select * from customers where lower(email) = :email order by customer_id limit 1
            """, nativeQuery = true)
    Optional<Customer> findByEmail(@Param("email") String email);
}
