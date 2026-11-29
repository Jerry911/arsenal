package com.pleysje.security;

import com.pleysje.domain.User;
import com.pleysje.repo.UserRepository;
import com.pleysje.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Access to the logged in user. All user data queries are scoped with {@link #id()}. */
@Component
public class CurrentUser {

    private final UserRepository users;

    public CurrentUser(UserRepository users) {
        this.users = users;
    }

    public Long id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AppUserDetails p) {
            return p.id();
        }
        throw new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized");
    }

    public User user() {
        return users.findById(id()).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized"));
    }
}
