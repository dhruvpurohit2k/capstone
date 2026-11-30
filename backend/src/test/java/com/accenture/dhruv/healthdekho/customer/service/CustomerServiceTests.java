package com.accenture.dhruv.healthdekho.customer.service;

import com.accenture.dhruv.healthdekho.customer.model.Customer;
import com.accenture.dhruv.healthdekho.customer.repository.CustomerRepository;
import com.accenture.dhruv.healthdekho.exception.DuplicateEntityException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.util.ReflectionTestUtils.setField;

class CustomerServiceTests {

    private static final String EMAIL = "customer@example.test";

    private final CustomerRepository repository = mock();
    private final CustomerService service = new CustomerService(repository);

    @Test
    void savesAndFlushesNewCustomerWithNormalizedEmail() {
        var customer = new Customer();
        customer.setEmail("Customer@Example.Test");
        when(repository.save(customer)).thenReturn(customer);

        assertThat(service.create(customer)).isSameAs(customer);
        assertThat(customer.getEmail()).isEqualTo(EMAIL);

        var order = inOrder(repository);
        order.verify(repository).findByEmail(EMAIL);
        order.verify(repository).save(customer);
        order.verify(repository).flush();
    }

    @Test
    void rejectsCreationWithAnExistingIdBeforeCallingRepository() {
        var customer = new Customer();
        setField(customer, "id", 42L);

        assertThatThrownBy(() -> service.create(customer))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("New records must use a generated ID");
        verifyNoInteractions(repository);
    }

    @Test
    void rejectsDuplicateEmailBeforeInserting() {
        var customer = new Customer();
        customer.setEmail("Customer@Example.Test");
        when(repository.findByEmail(EMAIL)).thenReturn(Optional.of(new Customer()));

        assertDuplicateEmail(customer);

        verify(repository, never()).save(any(Customer.class));
    }

    @Test
    void translatesUniqueConstraintViolationWhenAConcurrentInsertWins() {
        var customer = new Customer();
        customer.setEmail(EMAIL);
        var duplicate = new SQLException("Unique constraint violation", "23505");
        doThrow(new DataIntegrityViolationException("Insert failed", duplicate)).when(repository).flush();

        assertDuplicateEmail(customer);

        verify(repository).save(customer);
    }

    @Test
    void propagatesOtherSqlIntegrityViolations() {
        var customer = new Customer();
        customer.setEmail(EMAIL);
        var missingRequiredValue = new SQLException("Not-null constraint violation", "23502");
        var failure = new DataIntegrityViolationException("Insert failed", missingRequiredValue);
        when(repository.save(customer)).thenThrow(failure);

        assertThatThrownBy(() -> service.create(customer)).isSameAs(failure);
    }

    @Test
    void propagatesIntegrityViolationsWithoutAnSqlCause() {
        var customer = new Customer();
        customer.setEmail(EMAIL);
        var failure = new DataIntegrityViolationException("Persistence validation failed");
        when(repository.save(customer)).thenThrow(failure);

        assertThatThrownBy(() -> service.create(customer)).isSameAs(failure);
    }

    private void assertDuplicateEmail(Customer customer) {
        assertThatThrownBy(() -> service.create(customer))
                .isInstanceOf(DuplicateEntityException.class)
                .hasMessage("A customer with this email already exists");
    }
}
