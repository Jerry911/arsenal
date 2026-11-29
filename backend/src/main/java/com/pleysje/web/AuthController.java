package com.pleysje.web;

import com.pleysje.domain.User;
import com.pleysje.repo.UserRepository;
import com.pleysje.security.AppUserDetails;
import com.pleysje.security.CurrentUser;
import com.pleysje.security.LoginAttemptService;
import com.pleysje.service.UserService;
import com.pleysje.web.Dtos.LoginRequest;
import com.pleysje.web.Dtos.RegisterRequest;
import com.pleysje.web.Dtos.SessionUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authManager;
    private final SecurityContextRepository contextRepository;
    private final LoginAttemptService attempts;
    private final UserRepository users;
    private final UserService userService;
    private final CurrentUser current;

    public AuthController(AuthenticationManager authManager, SecurityContextRepository contextRepository,
                          LoginAttemptService attempts, UserRepository users, UserService userService,
                          CurrentUser current) {
        this.authManager = authManager;
        this.contextRepository = contextRepository;
        this.attempts = attempts;
        this.users = users;
        this.userService = userService;
        this.current = current;
    }

    /** Makes sure the XSRF-TOKEN cookie is set. */
    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("headerName", token.getHeaderName(), "token", token.getToken());
    }

    @PostMapping("/login")
    public SessionUser login(@Valid @RequestBody LoginRequest req, HttpServletRequest request,
                             HttpServletResponse response) {
        if (attempts.isLocked(req.email())) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "locked", "Too many attempts, try again later");
        }
        Authentication auth;
        try {
            auth = authManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(req.email().trim(), req.password()));
        } catch (DisabledException e) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "account_disabled", "Account disabled");
        } catch (AuthenticationException e) {
            attempts.failed(req.email());
            throw new ApiException(HttpStatus.UNAUTHORIZED, "bad_credentials", "Wrong e-mail or password");
        }
        attempts.succeeded(req.email());
        AppUserDetails principal = ((AppUserDetails) auth.getPrincipal()).withoutPassword();

        // new session id against session fixation
        request.getSession(true);
        request.changeSessionId();
        SecurityContext ctx = SecurityContextHolder.createEmptyContext();
        ctx.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
        SecurityContextHolder.setContext(ctx);
        contextRepository.saveContext(ctx, request, response);

        User u = users.findById(principal.id()).orElseThrow();
        u.lastLoginAt = Instant.now();
        users.save(u);
        return SessionUser.of(u);
    }

    @PostMapping("/register")
    public SessionUser register(@Valid @RequestBody RegisterRequest req, HttpServletRequest request,
                                HttpServletResponse response) {
        userService.register(req);
        return login(new LoginRequest(req.email(), req.password()), request, response);
    }

    @GetMapping("/me")
    public SessionUser me() {
        return SessionUser.of(current.user());
    }
}
