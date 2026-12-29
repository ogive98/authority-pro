package com.authoritypro.platform.identity.infrastructure.http;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.UUID;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.session.FindByIndexNameSessionRepository;

/** Single session-rotation path shared by password and federated sign-in. */
final class AuthenticatedSession {
    private AuthenticatedSession() {}

    static void start(
            UUID userId,
            HttpServletRequest request,
            HttpServletResponse response,
            HttpSessionSecurityContextRepository contextRepository) {
        request.getSession(true);
        // Fixation protection: the pre-authentication identifier never survives login.
        request.changeSessionId();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(userId.toString(), null, List.of()));
        request.getSession(false)
                .setAttribute(FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME, userId.toString());
        contextRepository.saveContext(context, request, response);
    }
}
