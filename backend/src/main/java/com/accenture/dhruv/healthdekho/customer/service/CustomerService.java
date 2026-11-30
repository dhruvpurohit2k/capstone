package com.accenture.dhruv.healthdekho.customer.service;

import com.accenture.dhruv.healthdekho.customer.model.Customer;
import com.accenture.dhruv.healthdekho.customer.repository.CustomerRepository;
import com.accenture.dhruv.healthdekho.exception.DuplicateEntityException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;

@Service
public class CustomerService {

    private final CustomerRepository repository;

    public CustomerService(CustomerRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public Customer create(Customer entity) {
        if (entity.getId() != null) {
            throw new IllegalArgumentException("New records must use a generated ID");
        }

        String email = entity.getEmail().toLowerCase(Locale.ROOT);

        if (repository.findByEmail(email).isPresent()) {
            throw duplicateEmail();
        }

        entity.setEmail(email);

        try {
            Customer customer = repository.save(entity);
            repository.flush();
            return customer;
        } catch (DataIntegrityViolationException error) {
            if (error.getMostSpecificCause() instanceof SQLException sql
                    && "23505".equals(sql.getSQLState())) {
                throw duplicateEmail();
            }
            throw error;
        }
    }

    @Transactional(readOnly = true)
    public Optional<Customer> findById(long id) {
        return repository.findById(id);
    }

    @Transactional(readOnly = true)
    public Optional<Customer> findByEmail(String email) {
        return repository.findByEmail(email.toLowerCase(Locale.ROOT));
    }

    private DuplicateEntityException duplicateEmail() {
        return new DuplicateEntityException(
                "email",
                "A customer with this email already exists"
        );
    }
}
