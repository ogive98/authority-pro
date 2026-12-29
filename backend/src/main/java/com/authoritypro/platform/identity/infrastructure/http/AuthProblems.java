package com.authoritypro.platform.identity.infrastructure.http;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import tools.jackson.databind.json.JsonMapper;

/** One input-independent RFC 9457 envelope for every authentication failure. */
public final class AuthProblems implements AuthenticationEntryPoint, AccessDeniedHandler {
    public static final String SESSION_COOKIE = "AUTHORITY_PRO_SESSION";

    public enum Code {
        AUTHENTICATION_REQUIRED(HttpStatus.UNAUTHORIZED, "authentication-required", "Authentication is required."),
        SESSION_EXPIRED(HttpStatus.UNAUTHORIZED, "session-expired", "The session is no longer valid."),
        AUTHORIZATION_DENIED(HttpStatus.FORBIDDEN, "authorization-denied", "The request is not permitted."),
        CSRF_REJECTED(HttpStatus.FORBIDDEN, "csrf-rejected", "The request could not be verified."),
        AUTHENTICATION_THROTTLED(
                HttpStatus.TOO_MANY_REQUESTS, "authentication-throttled", "Too many authentication attempts."),
        SCOPE_INVALID(HttpStatus.FORBIDDEN, "scope-invalid", "The requested scope is not available."),
        SESSION_STORE_UNAVAILABLE(
                HttpStatus.SERVICE_UNAVAILABLE, "session-store-unavailable", "The session service is unavailable."),
        SESSION_NOT_FOUND(HttpStatus.NOT_FOUND, "session-not-found", "The session is not part of this account."),
        SESSION_CURRENT(HttpStatus.CONFLICT, "session-current", "The current session cannot be revoked here."),
        OIDC_UNAVAILABLE(
                HttpStatus.SERVICE_UNAVAILABLE, "oidc-unavailable", "The Control Center sign-in is not available.");

        private final HttpStatus status;
        private final String type;
        private final String detail;

        Code(HttpStatus status, String type, String detail) {
            this.status = status;
            this.type = type;
            this.detail = detail;
        }

        public HttpStatus status() {
            return status;
        }
    }

    private final JsonMapper mapper;
    private final String sessionCookie;

    public AuthProblems(JsonMapper mapper) {
        this(mapper, SESSION_COOKIE);
    }

    public AuthProblems(JsonMapper mapper, String sessionCookie) {
        this.mapper = mapper;
        this.sessionCookie = sessionCookie;
    }

    public ProblemDetail create(Code code) {
        UUID occurrence = UUID.randomUUID();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.status, code.detail);
        problem.setTitle(code.status.getReasonPhrase());
        problem.setType(URI.create("urn:authority-pro:problem:" + code.type));
        problem.setInstance(URI.create("urn:uuid:" + occurrence));
        problem.setProperty("code", code.name());
        problem.setProperty("traceId", occurrence.toString().replace("-", ""));
        return problem;
    }

    public ResponseEntity<ProblemDetail> response(Code code) {
        return ResponseEntity.status(code.status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .body(create(code));
    }

    public void write(HttpServletResponse response, Code code) throws IOException {
        byte[] body = mapper.writeValueAsBytes(create(code));
        response.resetBuffer();
        response.setStatus(code.status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setContentLength(body.length);
        response.getOutputStream().write(body);
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException {
        write(response, sessionPresented(request) ? Code.SESSION_EXPIRED : Code.AUTHENTICATION_REQUIRED);
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException exception)
            throws IOException {
        write(response, exception instanceof CsrfException ? Code.CSRF_REJECTED : Code.AUTHORIZATION_DENIED);
    }

    private boolean sessionPresented(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (sessionCookie.equals(cookie.getName())) return true;
            }
        }
        String header = request.getHeader("Cookie");
        return header != null && header.contains(sessionCookie + "=");
    }
}
