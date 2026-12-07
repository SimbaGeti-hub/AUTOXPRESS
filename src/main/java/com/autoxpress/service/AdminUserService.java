package com.autoxpress.service;

import com.autoxpress.dto.UserForm;
import com.autoxpress.dto.UserRow;
import com.autoxpress.entity.Role;
import com.autoxpress.entity.User;
import com.autoxpress.exception.BusinessException;
import com.autoxpress.exception.ResourceNotFoundException;
import com.autoxpress.repository.RoleRepository;
import com.autoxpress.repository.UserRepository;
import com.autoxpress.security.AppUserDetails;
import com.autoxpress.util.Text;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminUserService {

    private static final int PAGE_SIZE = 10;
    private static final DateTimeFormatter WHEN =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm").withZone(ZoneId.of("Africa/Kampala"));
    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnpqrstuvwxyz";
    private static final String DIGITS = "23456789";

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;
    private final AuditService audit;
    private final SecureRandom random = new SecureRandom();

    public AdminUserService(UserRepository users, RoleRepository roles, PasswordEncoder encoder, AuditService audit) {
        this.users = users;
        this.roles = roles;
        this.encoder = encoder;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<UserRow> search(String q, String role, int page) {
        String cleanRole = List.of("ADMIN", "MANAGER", "CASHIER", "MECHANIC").contains(role) ? role : "all";
        String text = q == null ? "" : q.trim();
        Instant now = Instant.now();
        return users.search(text, cleanRole, PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by("fullName").ascending()))
                .map(u -> new UserRow(u,
                        u.getLockedUntil() != null && u.getLockedUntil().isAfter(now),
                        u.getLastLoginAt() == null ? "Never" : WHEN.format(u.getLastLoginAt())));
    }

    @Transactional(readOnly = true)
    public User get(Long id) {
        return users.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    @Transactional(readOnly = true)
    public List<Role> roles() {
        return roles.findAllByOrderByNameAsc();
    }

    @Transactional(readOnly = true)
    public boolean usernameTaken(String username) {
        return users.existsByUsernameIgnoreCase(username == null ? "" : username.trim());
    }

    @Transactional(readOnly = true)
    public boolean emailTaken(String email, Long excludeId) {
        String clean = Text.blankToNull(email);
        if (clean == null) {
            return false;
        }
        return excludeId == null ? users.existsByEmailIgnoreCase(clean) : users.existsByEmailIgnoreCaseAndIdNot(clean, excludeId);
    }

    /** Creates the user and returns the temporary password, which is shown once and never stored in clear. */
    @Transactional
    public String create(UserForm form, AppUserDetails actor) {
        User u = new User();
        u.setUsername(form.getUsername().trim());
        u.setFullName(form.getFullName().trim());
        u.setEmail(Text.blankToNull(form.getEmail()));
        u.setRole(roleOf(form.getRoleName()));
        String temp = tempPassword();
        u.setPasswordHash(encoder.encode(temp));
        u.setMustChangePassword(true);
        users.save(u);
        audit.log(actor.getId(), actor.getUsername(), "USER_CREATED", "users", u.getId(),
                detail("username", u.getUsername(), "role", form.getRoleName()), null);
        return temp;
    }

    @Transactional
    public User update(Long id, UserForm form, AppUserDetails actor) {
        User u = get(id);
        if (u.getId().equals(actor.getId()) && u.getRole().getName().equals(form.getRoleName()) == false) {
            throw new BusinessException("You cannot change your own role.");
        }
        String oldRole = u.getRole().getName();
        u.setFullName(form.getFullName().trim());
        u.setEmail(Text.blankToNull(form.getEmail()));
        u.setRole(roleOf(form.getRoleName()));
        audit.log(actor.getId(), actor.getUsername(), "USER_UPDATED", "users", u.getId(),
                detail("username", u.getUsername(), "old_role", oldRole, "new_role", form.getRoleName()), null);
        return u;
    }

    @Transactional
    public User setActive(Long id, boolean active, AppUserDetails actor) {
        User u = get(id);
        if (active == false && u.getId().equals(actor.getId())) {
            throw new BusinessException("You cannot deactivate your own account.");
        }
        u.setActive(active);
        audit.log(actor.getId(), actor.getUsername(), active ? "USER_ACTIVATED" : "USER_DEACTIVATED",
                "users", u.getId(), detail("username", u.getUsername()), null);
        return u;
    }

    @Transactional
    public String resetPassword(Long id, AppUserDetails actor) {
        User u = get(id);
        String temp = tempPassword();
        u.setPasswordHash(encoder.encode(temp));
        u.setMustChangePassword(true);
        u.setFailedAttempts((short) 0);
        u.setLockedUntil(null);
        audit.log(actor.getId(), actor.getUsername(), "PASSWORD_RESET", "users", u.getId(),
                detail("username", u.getUsername()), null);
        return temp;
    }

    @Transactional
    public User unlock(Long id, AppUserDetails actor) {
        User u = get(id);
        u.setFailedAttempts((short) 0);
        u.setLockedUntil(null);
        audit.log(actor.getId(), actor.getUsername(), "USER_UNLOCKED", "users", u.getId(),
                detail("username", u.getUsername()), null);
        return u;
    }

    private Role roleOf(String name) {
        return roles.findByName(name).orElseThrow(() -> new BusinessException("The chosen role does not exist."));
    }

    private String tempPassword() {
        List<Character> chars = new ArrayList<>();
        for (int i = 0; i < 3; i++) { chars.add(UPPER.charAt(random.nextInt(UPPER.length()))); }
        for (int i = 0; i < 4; i++) { chars.add(LOWER.charAt(random.nextInt(LOWER.length()))); }
        for (int i = 0; i < 3; i++) { chars.add(DIGITS.charAt(random.nextInt(DIGITS.length()))); }
        Collections.shuffle(chars, random);
        StringBuilder sb = new StringBuilder();
        chars.forEach(sb::append);
        return sb.toString();
    }

    private Map<String, Object> detail(Object... keyValues) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            m.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return m;
    }
}
