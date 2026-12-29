package com.authoritypro.platform.identity.infrastructure.http;

import com.authoritypro.platform.identity.application.OidcException;
import com.authoritypro.platform.identity.application.OidcLoginService;
import com.authoritypro.platform.identity.application.SessionLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Federated sign-in against the Authority Control Center: availability probe, authorization
 * start and single-use callback. Browser outcomes are always redirects to the configured web
 * origin; provider errors, state and token values are never echoed to the browser.
 */
@ConditionalOnBean(DataSource.class)
@RestController
@RequestMapping("/api/v1/auth/oidc")
public final class OidcAuthController {
    private final OidcLoginService logins;
    private final SessionLimiter sessions;
    private final HttpSessionSecurityContextRepository contextRepository;
    private final AuthProblems problems;

    public OidcAuthController(
            OidcLoginService logins,
            SessionLimiter sessions,
            @Qualifier("authSecurityContextRepository") HttpSessionSecurityContextRepository contextRepository,
            AuthProblems problems) {
        this.logins = logins;
        this.sessions = sessions;
        this.contextRepository = contextRepository;
        this.problems = problems;
    }

    @GetMapping("/availability")
    ResponseEntity<OidcAvailability> availability() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new OidcAvailability(logins.enabled()));
    }

    @GetMapping("/start")
    ResponseEntity<?> start(@RequestParam(required = false) String returnUrl, HttpServletRequest request) {
        if (!logins.enabled()) return problems.response(AuthProblems.Code.OIDC_UNAVAILABLE);
        try {
            OidcLoginService.PendingLogin pending = logins.begin(returnUrl);
            URI destination = logins.authorizationUri(pending);
            request.getSession(true).setAttribute(OidcSessionAttributes.PENDING, pending);
            return ResponseEntity.status(HttpStatus.FOUND)
                    .location(destination)
                    .cacheControl(CacheControl.noStore())
                    .build();
        } catch (OidcException unavailable) {
            return problems.response(AuthProblems.Code.OIDC_UNAVAILABLE);
        }
    }

    @GetMapping("/callback")
    ResponseEntity<?> callback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error,
            HttpServletRequest request,
            HttpServletResponse response) {
        if (!logins.enabled()) return redirectError("disabled", null, request, response);
        HttpSession session = request.getSession(false);
        Object stored = session == null ? null : session.getAttribute(OidcSessionAttributes.PENDING);
        if (session != null) session.removeAttribute(OidcSessionAttributes.PENDING);
        if (!(stored instanceof OidcLoginService.PendingLogin pending)) {
            return redirectError("expired", null, request, response);
        }
        if (error != null && !error.isBlank()) {
            return redirectError("provider", pending.returnUrl(), request, response);
        }
        if (!OidcLoginService.stateMatches(state, pending)) {
            return redirectError("state", null, request, response);
        }
        OidcLoginService.CompletedLogin completed;
        try {
            completed = logins.complete(pending, code);
        } catch (OidcException refusal) {
            return redirectError(errorCode(refusal.kind()), pending.returnUrl(), request, response);
        } catch (RuntimeException unavailable) {
            return redirectError("unavailable", pending.returnUrl(), request, response);
        }
        try {
            sessions.makeRoom(completed.userId().toString());
            AuthenticatedSession.start(completed.userId(), request, response, contextRepository);
            if (completed.refreshToken() != null && !completed.refreshToken().isBlank()) {
                request.getSession(false).setAttribute(OidcSessionAttributes.REFRESH_TOKEN, completed.refreshToken());
            }
        } catch (RuntimeException unavailable) {
            return redirectError("unavailable", pending.returnUrl(), request, response);
        }
        String target = logins.settings().webOrigin() + pending.returnUrl();
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(target))
                .cacheControl(CacheControl.noStore())
                .build();
    }

    private ResponseEntity<?> redirectError(
            String code, String returnUrl, HttpServletRequest request, HttpServletResponse response) {
        HttpSession existing = request.getSession(false);
        if (existing != null) existing.removeAttribute(OidcSessionAttributes.PENDING);
        if (logins.settings().webOrigin() == null) {
            return problems.response(AuthProblems.Code.OIDC_UNAVAILABLE);
        }
        String target = logins.settings().webOrigin() + "/login?oidcError=" + encode(code);
        if (returnUrl != null) target += "&returnUrl=" + encode(returnUrl);
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(target))
                .cacheControl(CacheControl.noStore())
                .build();
    }

    private static String errorCode(OidcException.Kind kind) {
        return switch (kind) {
            case PENDING_EXPIRED -> "expired";
            case PROVIDER_REFUSED, TOKEN_INVALID -> "provider";
            case ACCOUNT_UNLINKED -> "unlinked";
            case ACCOUNT_DISABLED -> "locked";
            case ACCOUNT_CONFLICT -> "conflict";
            case PROVIDER_UNAVAILABLE, STORE_UNAVAILABLE -> "unavailable";
        };
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    public record OidcAvailability(boolean enabled) {}
}
