package com.pleysje.security;

import com.pleysje.domain.User;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** The authenticated principal kept in the session. Only holds the id and role, never personal data. */
public record AppUserDetails(Long id, String email, String passwordHash, String role, boolean enabled)
        implements UserDetails {

    public static AppUserDetails of(User u) {
        return new AppUserDetails(u.id, u.email, u.passwordHash, u.role.name(), u.enabled);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    /** Never keep the password hash in the session. */
    public AppUserDetails withoutPassword() {
        return new AppUserDetails(id, email, null, role, enabled);
    }
}
