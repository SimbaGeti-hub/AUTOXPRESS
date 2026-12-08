package com.autoxpress.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.autoxpress.entity.Role;
import com.autoxpress.entity.User;
import com.autoxpress.exception.InvalidPasswordException;
import com.autoxpress.repository.UserRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository users;
    @Mock
    private PasswordEncoder encoder;
    @Mock
    private AuditService audit;

    private UserService service;

    @BeforeEach
    void setUp() {
        service = new UserService(users, encoder, audit);
    }

    private User user() {
        Role role = new Role();
        role.setName("CASHIER");
        User u = new User();
        u.setUsername("cashier1");
        u.setFullName("Test Cashier");
        u.setPasswordHash("hash");
        u.setRole(role);
        return u;
    }

    @Test
    void accountIsLockedAfterFiveWrongPasswords() {
        User u = user();
        when(users.findByUsernameIgnoreCase("cashier1")).thenReturn(Optional.of(u));

        for (int i = 0; i < 4; i++) {
            service.recordFailedLogin("cashier1", "127.0.0.1");
        }
        assertThat(u.getFailedAttempts()).isEqualTo((short) 4);
        assertThat(u.getLockedUntil()).isNull();

        service.recordFailedLogin("cashier1", "127.0.0.1");
        assertThat(u.getLockedUntil()).isAfter(Instant.now());
        assertThat(u.getFailedAttempts()).isZero();
    }

    @Test
    void successfulLoginClearsTheFailureCounter() {
        User u = user();
        u.setFailedAttempts((short) 3);
        when(users.findById(5L)).thenReturn(Optional.of(u));

        service.recordSuccessfulLogin(5L, "127.0.0.1");

        assertThat(u.getFailedAttempts()).isZero();
        assertThat(u.getLastLoginAt()).isNotNull();
    }

    @Test
    void changingPasswordWithTheWrongCurrentPasswordIsRefused() {
        User u = user();
        when(users.findById(7L)).thenReturn(Optional.of(u));
        when(encoder.matches("wrong", "hash")).thenReturn(false);

        assertThatThrownBy(() -> service.changePassword(7L, "wrong", "New@12345"))
                .isInstanceOf(InvalidPasswordException.class)
                .hasMessageContaining("current password");
    }

    @Test
    void changingPasswordStoresTheNewHashAndClearsTheForcedChange() {
        User u = user();
        u.setMustChangePassword(true);
        when(users.findById(7L)).thenReturn(Optional.of(u));
        when(encoder.matches("Old@1234", "hash")).thenReturn(true);
        when(encoder.matches("New@12345", "hash")).thenReturn(false);
        when(encoder.encode("New@12345")).thenReturn("newhash");

        service.changePassword(7L, "Old@1234", "New@12345");

        assertThat(u.getPasswordHash()).isEqualTo("newhash");
        assertThat(u.isMustChangePassword()).isFalse();
    }
}
