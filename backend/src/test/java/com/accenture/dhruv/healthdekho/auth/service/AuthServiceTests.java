package com.accenture.dhruv.healthdekho.auth.service;

import com.accenture.dhruv.healthdekho.auth.dto.LoginRequest;
import com.accenture.dhruv.healthdekho.auth.dto.LoginResponse;
import com.accenture.dhruv.healthdekho.config.JwtConfig;
import com.accenture.dhruv.healthdekho.customer.model.Customer;
import com.accenture.dhruv.healthdekho.customer.repository.CustomerRepository;
import com.accenture.dhruv.healthdekho.exception.UnauthenticatedException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.any;

class AuthServiceTests {

    private static final String ADMIN_PASSWORD = "fixture-admin-password";
    private static final String EMAIL = "customer@example.test";

    private final CustomerRepository customers = mock(CustomerRepository.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder(4);

    private final JwtConfig jwt = new JwtConfig(
            mapper,
            "plain!key",
            Duration.ofMinutes(15),
            Duration.ofDays(7),
            true
    );

    @Test
    void customerCanAuthenticateWithConfiguredAdminPassword() {
        var customer = mock(Customer.class);

        when(customer.getId()).thenReturn(42L);
        when(customer.getEmail()).thenReturn(EMAIL);

        when(customers.findByEmail(EMAIL))
                .thenReturn(Optional.of(customer));

        var auth = service();

        long customerId = auth.authenticate(
                new LoginRequest(EMAIL, ADMIN_PASSWORD)
        );

        assertThat(customerId).isEqualTo(42L);
    }

    @Test
    void authenticationFailsWithWrongPassword() {
        var customer = mock(Customer.class);

        when(customer.getId()).thenReturn(42L);
        when(customer.getEmail()).thenReturn(EMAIL);

        when(customers.findByEmail(EMAIL))
                .thenReturn(Optional.of(customer));

        var auth = service();

        assertThatThrownBy(() ->
                auth.authenticate(
                        new LoginRequest(EMAIL, "wrong-password")
                )
        )
                .isInstanceOf(UnauthenticatedException.class)
                .hasMessageContaining("Invalid email or password");
    }

    @Test
    void authenticationFailsForUnknownCustomer() {
        when(customers.findByEmail(EMAIL))
                .thenReturn(Optional.empty());

        var auth = service();

        assertThatThrownBy(() ->
                auth.authenticate(
                        new LoginRequest(EMAIL, ADMIN_PASSWORD)
                )
        )
                .isInstanceOf(UnauthenticatedException.class)
                .hasMessageContaining("Invalid email or password");
    }

    @Test
    void refreshFailsWhenCustomerDoesNotExist() {
        var auth = service();

        String refreshToken = jwt.refreshCookie(99L).getValue();

        assertThatThrownBy(() ->
                auth.refresh(refreshToken)
        )
                .isInstanceOf(UnauthenticatedException.class);
    }

    private AuthService service() {
        return new AuthService(
                customers,
                passwords,
                jwt,
                mapper,
                ADMIN_PASSWORD
        );
    }
}