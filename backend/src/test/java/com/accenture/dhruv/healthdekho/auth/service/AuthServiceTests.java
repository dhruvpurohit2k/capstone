package com.accenture.dhruv.healthdekho.auth.service;

import com.accenture.dhruv.healthdekho.auth.dto.LoginRequest;
import com.accenture.dhruv.healthdekho.config.JwtConfig;
import com.accenture.dhruv.healthdekho.customer.model.Customer;
import com.accenture.dhruv.healthdekho.customer.repository.CustomerRepository;
import com.accenture.dhruv.healthdekho.exception.UnauthenticatedException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthServiceTests {

    private static final String EMAIL = "customer@example.test";
    private static final String PASSWORD = "fixture-password";

    private final CustomerRepository customers = mock();
    private final AuthService auth = new AuthService(customers, mock(PasswordEncoder.class),
            mock(JwtConfig.class), new ObjectMapper(), PASSWORD);

    @Test
    void signsInAnExistingCustomerWithTheConfiguredPassword() {
        var customer = mock(Customer.class);
        when(customer.getId()).thenReturn(42L);
        when(customers.findByEmail(EMAIL)).thenReturn(Optional.of(customer));

        assertThat(auth.authenticate(new LoginRequest("CUSTOMER@example.test", PASSWORD))).isEqualTo(42L);
        assertThatThrownBy(() -> auth.authenticate(new LoginRequest(EMAIL, "incorrect")))
                .isInstanceOf(UnauthenticatedException.class);
    }

    @Test
    void rejectsAnUnknownCustomerEvenWithTheConfiguredPassword() {
        assertThatThrownBy(() -> auth.authenticate(new LoginRequest("missing@example.test", PASSWORD)))
                .isInstanceOf(UnauthenticatedException.class);
    }

    @Test
    void rejectsAnInvalidRefreshToken() {
        assertThatThrownBy(() -> auth.refresh("invalid")).isInstanceOf(UnauthenticatedException.class);
    }
}
