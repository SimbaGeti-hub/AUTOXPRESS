package com.autoxpress.service;

import com.autoxpress.entity.User;
import com.autoxpress.exception.InvalidPasswordException;
import com.autoxpress.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AuditService audit;

    public UserService(UserRepository users, PasswordEncoder encoder, AuditService audit) {
        this.users = users;
        this.encoder = encoder;
        this.audit = audit;
    }

    @Transactional
    public void recordSuccessfulLogin(Long userId, String ip) {
        User user = users.findById(userId).orElseThrow();
        user.setFailedAttempts((short) 0);
        user.setLockedUntil(null);
        user.setLastLoginAt(Instant.now());
        audit.log(user.getId(), user.getUsername(), "LOGIN", "users", user.getId(), null, ip);
    }

    @Transactional
    public void recordFailedLogin(String username, String ip) {
        Optional<User> found = username == null || username.isBlank()
                ? Optional.empty()
                : users.findByUsernameIgnoreCase(username.trim());
        if (found.isEmpty()) {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("reason", "unknown username");
            audit.log(null, username, "LOGIN_FAILED", "users", null, details, ip);
            return;
        }
        User user = found.get();
        int attempts = user.getFailedAttempts() + 1;
        Map<String, Object> details = new LinkedHashMap<>();
        if (attempts >= MAX_FAILED_ATTEMPTS) {
            user.setLockedUntil(Instant.now().plus(LOCK_DURATION));
            user.setFailedAttempts((short) 0);
            details.put("lockedMinutes", LOCK_DURATION.toMinutes());
            audit.log(user.getId(), user.getUsername(), "ACCOUNT_LOCKED", "users", user.getId(), details, ip);
        } else {
            user.setFailedAttempts((short) attempts);
            details.put("attempt", attempts);
            audit.log(user.getId(), user.getUsername(), "LOGIN_FAILED", "users", user.getId(), details, ip);
        }
    }

    @Transactional(readOnly = true)
    public boolean isLocked(String username) {
        if (username == null || username.isBlank()) {
            return false;
        }
        return users.findByUsernameIgnoreCase(username.trim())
                .map(u -> u.getLockedUntil() != null && u.getLockedUntil().isAfter(Instant.now()))
                .orElse(false);
    }

    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword) {
        User user = users.findById(userId).orElseThrow();
        if (encoder.matches(currentPassword, user.getPasswordHash()) == false) {
            throw new InvalidPasswordException("Your current password is not correct.");
        }
        if (encoder.matches(newPassword, user.getPasswordHash())) {
            throw new InvalidPasswordException("Choose a password that is different from the current one.");
        }
        user.setPasswordHash(encoder.encode(newPassword));
        user.setMustChangePassword(false);
        audit.log(user.getId(), user.getUsername(), "PASSWORD_CHANGED", "users", user.getId(), null, null);
    }
}
