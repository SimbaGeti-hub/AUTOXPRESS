package com.autoxpress.security;

import com.autoxpress.entity.User;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** The logged-in user as Spring Security sees them. Roles become ROLE_ADMIN, ROLE_CASHIER and so on. */
public class AppUserDetails implements UserDetails {

    private static final long serialVersionUID = 1L;

    private final Long id;
    private final String username;
    private final String fullName;
    private final String passwordHash;
    private final String roleName;
    private final boolean active;
    private final Instant lockedUntil;
    private boolean mustChangePassword;

    public AppUserDetails(User user) {
        this.id = user.getId();
        this.username = user.getUsername();
        this.fullName = user.getFullName();
        this.passwordHash = user.getPasswordHash();
        this.roleName = user.getRole().getName();
        this.active = user.isActive();
        this.lockedUntil = user.getLockedUntil();
        this.mustChangePassword = user.isMustChangePassword();
    }

    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public String getRoleName() { return roleName; }
    public boolean isMustChangePassword() { return mustChangePassword; }
    public void setMustChangePassword(boolean mustChangePassword) { this.mustChangePassword = mustChangePassword; }

    public String getInitial() {
        return fullName == null || fullName.isBlank() ? "?" : fullName.substring(0, 1).toUpperCase();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + roleName));
    }

    @Override
    public String getPassword() { return passwordHash; }

    @Override
    public String getUsername() { return username; }

    @Override
    public boolean isAccountNonExpired() { return true; }

    @Override
    public boolean isAccountNonLocked() { return lockedUntil == null || lockedUntil.isBefore(Instant.now()); }

    @Override
    public boolean isCredentialsNonExpired() { return true; }

    @Override
    public boolean isEnabled() { return active; }
}
