package com.pleysje.security;

import com.pleysje.repo.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Re-checks the logged in user on every request, so that disabling, deleting or changing the
 * role of an account takes effect immediately instead of at the next login.
 */
public class SessionRefreshFilter extends OncePerRequestFilter {

    private final UserRepository users;

    public SessionRefreshFilter(UserRepository users) {
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        SecurityContext ctx = SecurityContextHolder.getContext();
        Authentication auth = ctx.getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AppUserDetails p) {
            var user = users.findById(p.id()).orElse(null);
            if (user == null || !user.enabled) {
                SecurityContextHolder.clearContext();
                HttpSession session = request.getSession(false);
                if (session != null) {
                    session.invalidate();
                }
            } else if (!user.role.name().equals(p.role()) || !user.email.equals(p.email())) {
                AppUserDetails fresh = AppUserDetails.of(user).withoutPassword();
                var token = UsernamePasswordAuthenticationToken.authenticated(fresh, null, fresh.getAuthorities());
                SecurityContext newCtx = SecurityContextHolder.createEmptyContext();
                newCtx.setAuthentication(token);
                SecurityContextHolder.setContext(newCtx);
                HttpSession session = request.getSession(false);
                if (session != null) {
                    session.setAttribute("SPRING_SECURITY_CONTEXT", newCtx);
                }
            }
        }
        chain.doFilter(request, response);
    }
}
