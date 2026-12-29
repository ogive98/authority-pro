package com.authoritypro.platform.identity.infrastructure.http;

import com.authoritypro.platform.identity.application.AuthenticationService;
import com.authoritypro.platform.identity.application.AuthenticationService.AuthenticatedUser;
import com.authoritypro.platform.identity.application.FederatedSessionRevoker;
import com.authoritypro.platform.identity.application.IdentityAccessException;
import com.authoritypro.platform.identity.application.OwnProfile;
import com.authoritypro.platform.identity.application.OwnProfileReader;
import com.authoritypro.platform.identity.application.SessionDirectory;
import com.authoritypro.platform.identity.application.SessionLimiter;
import com.authoritypro.platform.identity.application.SessionRevocation;
import com.authoritypro.platform.identity.domain.SessionPolicy;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Browser, same-origin authentication contract of IDENTITY-AND-ACCESS §10.5. The component only
 * exists alongside the runtime datasource, exactly like {@link AuthSecurityConfiguration}.
 */
@ConditionalOnBean(DataSource.class)
@RestController
@RequestMapping("/api/v1/auth")
public final class AuthController {
    private static final Duration ABSOLUTE_LIFETIME = SessionPolicy.standard().absoluteLifetime();

    private final AuthenticationService authentication;
    private final OwnProfileReader profiles;
    private final SessionLimiter sessions;
    private final SessionRevocation revocations;
    private final SessionDirectory directory;
    private final HttpSessionSecurityContextRepository contextRepository;
    private final CookieCsrfTokenRepository csrfTokens;
    private final AuthProblems problems;
    private final Clock clock;
    private final FederatedSessionRevoker federatedRevoker;

    public AuthController(
            AuthenticationService authentication,
            OwnProfileReader profiles,
            SessionLimiter sessions,
            SessionRevocation revocations,
            SessionDirectory directory,
            @Qualifier("authSecurityContextRepository") HttpSessionSecurityContextRepository contextRepository,
            CookieCsrfTokenRepository csrfTokens,
            AuthProblems problems,
            Clock clock) {
        this(
                authentication,
                profiles,
                sessions,
                revocations,
                directory,
                contextRepository,
                csrfTokens,
                problems,
                clock,
                token -> {});
    }

    @Autowired
    public AuthController(
            AuthenticationService authentication,
            OwnProfileReader profiles,
            SessionLimiter sessions,
            SessionRevocation revocations,
            SessionDirectory directory,
            @Qualifier("authSecurityContextRepository") HttpSessionSecurityContextRepository contextRepository,
            CookieCsrfTokenRepository csrfTokens,
            AuthProblems problems,
            Clock clock,
            FederatedSessionRevoker federatedRevoker) {
        this.authentication = authentication;
        this.profiles = profiles;
        this.sessions = sessions;
        this.revocations = revocations;
        this.directory = directory;
        this.contextRepository = contextRepository;
        this.csrfTokens = csrfTokens;
        this.problems = problems;
        this.clock = clock;
        this.federatedRevoker = federatedRevoker;
    }

    @GetMapping("/csrf")
    ResponseEntity<Void> csrf(HttpServletRequest request, HttpServletResponse response) {
        CsrfToken token = csrfTokens.generateToken(request);
        csrfTokens.saveToken(token, request, response);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @PostMapping("/login")
    ResponseEntity<?> login(
            @Valid @RequestBody LoginRequest body, HttpServletRequest request, HttpServletResponse response) {
        AuthenticatedUser user;
        try {
            user = authentication.authenticate(body.login(), body.password(), request.getRemoteAddr());
        } catch (IdentityAccessException refusal) {
            return problems.response(
                    switch (refusal.kind()) {
                        case AUTHENTICATION_THROTTLED -> AuthProblems.Code.AUTHENTICATION_THROTTLED;
                        case STORE_UNAVAILABLE -> AuthProblems.Code.SESSION_STORE_UNAVAILABLE;
                        case AUTHENTICATION_REFUSED -> AuthProblems.Code.AUTHENTICATION_REQUIRED;
                    });
        }
        try {
            sessions.makeRoom(user.userId().toString());
            startAuthenticatedSession(user, request, response);
        } catch (RuntimeException unavailable) {
            return problems.response(AuthProblems.Code.SESSION_STORE_UNAVAILABLE);
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            Object refreshToken = session.getAttribute(OidcSessionAttributes.REFRESH_TOKEN);
            session.invalidate();
            if (refreshToken instanceof String token && !token.isBlank()) {
                try {
                    federatedRevoker.revoke(token);
                } catch (RuntimeException ignored) {
                    // The local session is already gone; revocation stays best-effort.
                }
            }
        }
        SecurityContextHolder.clearContext();
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/sessions/revoke-others")
    ResponseEntity<?> revokeOtherSessions(HttpServletRequest request) {
        UUID userId = currentUserId();
        HttpSession session = request.getSession(false);
        if (userId == null || session == null) return problems.response(AuthProblems.Code.AUTHENTICATION_REQUIRED);
        try {
            int revoked = revocations.revokeOthers(userId.toString(), session.getId());
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new RevokedSessions(revoked));
        } catch (IdentityAccessException refusal) {
            return problems.response(
                    switch (refusal.kind()) {
                        case AUTHENTICATION_REFUSED, AUTHENTICATION_THROTTLED -> AuthProblems.Code
                                .AUTHENTICATION_REQUIRED;
                        case STORE_UNAVAILABLE -> AuthProblems.Code.SESSION_STORE_UNAVAILABLE;
                    });
        }
    }

    @GetMapping("/sessions")
    ResponseEntity<?> listSessions(HttpServletRequest request) {
        UUID userId = currentUserId();
        HttpSession session = request.getSession(false);
        if (userId == null || session == null) return problems.response(AuthProblems.Code.AUTHENTICATION_REQUIRED);
        try {
            return ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .body(directory.list(userId.toString(), session.getId()));
        } catch (IdentityAccessException refusal) {
            return problems.response(
                    switch (refusal.kind()) {
                        case AUTHENTICATION_REFUSED, AUTHENTICATION_THROTTLED -> AuthProblems.Code
                                .AUTHENTICATION_REQUIRED;
                        case STORE_UNAVAILABLE -> AuthProblems.Code.SESSION_STORE_UNAVAILABLE;
                    });
        }
    }

    @PostMapping("/sessions/revoke")
    ResponseEntity<?> revokeSession(@Valid @RequestBody RevokeSessionRequest body, HttpServletRequest request) {
        UUID userId = currentUserId();
        HttpSession session = request.getSession(false);
        if (userId == null || session == null) return problems.response(AuthProblems.Code.AUTHENTICATION_REQUIRED);
        try {
            return switch (directory.revoke(userId.toString(), body.reference(), session.getId())) {
                case REVOKED -> ResponseEntity.ok()
                        .cacheControl(CacheControl.noStore())
                        .body(new RevokedSessions(1));
                case CURRENT -> problems.response(AuthProblems.Code.SESSION_CURRENT);
                case UNKNOWN -> problems.response(AuthProblems.Code.SESSION_NOT_FOUND);
            };
        } catch (IdentityAccessException refusal) {
            return problems.response(
                    switch (refusal.kind()) {
                        case AUTHENTICATION_REFUSED, AUTHENTICATION_THROTTLED -> AuthProblems.Code.SESSION_NOT_FOUND;
                        case STORE_UNAVAILABLE -> AuthProblems.Code.SESSION_STORE_UNAVAILABLE;
                    });
        }
    }

    @GetMapping("/me")
    ResponseEntity<?> me(HttpServletRequest request) {
        UUID userId = currentUserId();
        if (userId == null) return problems.response(AuthProblems.Code.AUTHENTICATION_REQUIRED);
        HttpSession session = request.getSession(false);
        if (session != null && absoluteLifetimeExceeded(session)) {
            session.invalidate();
            return problems.response(AuthProblems.Code.SESSION_EXPIRED);
        }
        try {
            Optional<OwnProfile> profile = profiles.read(userId);
            if (profile.isEmpty()) {
                if (session != null) session.invalidate();
                return problems.response(AuthProblems.Code.SESSION_EXPIRED);
            }
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(profile.get());
        } catch (IdentityAccessException unavailable) {
            return problems.response(AuthProblems.Code.SESSION_STORE_UNAVAILABLE);
        }
    }

    private void startAuthenticatedSession(
            AuthenticatedUser user, HttpServletRequest request, HttpServletResponse response) {
        AuthenticatedSession.start(user.userId(), request, response, contextRepository);
    }

    private boolean absoluteLifetimeExceeded(HttpSession session) {
        return clock.millis() - session.getCreationTime() >= ABSOLUTE_LIFETIME.toMillis();
    }

    private static UUID currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        try {
            return UUID.fromString(authentication.getName());
        } catch (IllegalArgumentException malformed) {
            return null;
        }
    }

    record LoginRequest(@NotBlank @Size(max = 200) String login, @NotBlank @Size(max = 256) String password) {}

    record RevokeSessionRequest(@NotBlank @Size(max = 128) String reference) {}

    public record RevokedSessions(int revoked) {}
}
