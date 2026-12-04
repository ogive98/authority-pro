package com.authoritypro.platform.identity.infrastructure.session;

import com.authoritypro.platform.identity.application.IdentityAccessException;
import com.authoritypro.platform.identity.application.SessionDirectory;
import com.authoritypro.platform.identity.application.SessionLimiter;
import com.authoritypro.platform.identity.application.SessionRevocation;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;

/**
 * D2 best-effort pre-eviction before authentication completes; the authoritative cap is
 * enforced atomically by {@link CappedSessionRepository} in the insert transaction. The same
 * repository also backs self-service listing and revocation of the caller's sessions.
 */
public final class JdbcSessionLimiter implements SessionLimiter, SessionRevocation, SessionDirectory {
    public static final int MAX_CONCURRENT = 3;

    private final FindByIndexNameSessionRepository<? extends Session> repository;

    public JdbcSessionLimiter(FindByIndexNameSessionRepository<? extends Session> repository) {
        if (repository == null) throw new IllegalArgumentException("SESSION_REPOSITORY_REQUIRED");
        this.repository = repository;
    }

    @Override
    public void makeRoom(String userId) {
        if (userId == null || userId.isBlank()) throw IdentityAccessException.refused();
        try {
            Map<String, ? extends Session> sessions = repository.findByPrincipalName(userId);
            int excess = sessions.size() - (MAX_CONCURRENT - 1);
            if (excess <= 0) return;
            sessions.values().stream()
                    .sorted(Comparator.comparing(Session::getCreationTime))
                    .limit(excess)
                    .forEach(session -> repository.deleteById(session.getId()));
        } catch (RuntimeException failure) {
            throw IdentityAccessException.storeUnavailable(failure);
        }
    }

    @Override
    public int revokeOthers(String userId, String currentSessionId) {
        if (userId == null || userId.isBlank() || currentSessionId == null || currentSessionId.isBlank()) {
            throw IdentityAccessException.refused();
        }
        try {
            Map<String, ? extends Session> sessions = repository.findByPrincipalName(userId);
            int revoked = 0;
            for (Session session : sessions.values()) {
                if (session.getId().equals(currentSessionId)) continue;
                repository.deleteById(session.getId());
                revoked++;
            }
            return revoked;
        } catch (RuntimeException failure) {
            throw IdentityAccessException.storeUnavailable(failure);
        }
    }

    @Override
    public Inventory list(String userId, String currentSessionId) {
        requireOwner(userId);
        if (currentSessionId == null || currentSessionId.isBlank()) throw IdentityAccessException.refused();
        try {
            List<Summary> sessions = repository.findByPrincipalName(userId).values().stream()
                    .sorted(Comparator.comparing(Session::getCreationTime).reversed())
                    .map(session -> new Summary(
                            reference(session.getId()),
                            session.getCreationTime(),
                            session.getLastAccessedTime(),
                            session.getId().equals(currentSessionId)))
                    .toList();
            return new Inventory(sessions);
        } catch (RuntimeException failure) {
            throw IdentityAccessException.storeUnavailable(failure);
        }
    }

    @Override
    public Outcome revoke(String userId, String reference, String currentSessionId) {
        requireOwner(userId);
        if (reference == null || reference.isBlank() || currentSessionId == null || currentSessionId.isBlank()) {
            throw IdentityAccessException.refused();
        }
        try {
            for (Session session : repository.findByPrincipalName(userId).values()) {
                if (!reference.equals(reference(session.getId()))) continue;
                if (session.getId().equals(currentSessionId)) return Outcome.CURRENT;
                repository.deleteById(session.getId());
                return Outcome.REVOKED;
            }
            return Outcome.UNKNOWN;
        } catch (RuntimeException failure) {
            throw IdentityAccessException.storeUnavailable(failure);
        }
    }

    private static void requireOwner(String userId) {
        if (userId == null || userId.isBlank()) throw IdentityAccessException.refused();
    }

    static String reference(String sessionId) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(sessionId.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256_UNAVAILABLE", impossible);
        }
    }
}
