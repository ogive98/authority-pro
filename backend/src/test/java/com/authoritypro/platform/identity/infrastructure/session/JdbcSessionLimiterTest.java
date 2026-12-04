package com.authoritypro.platform.identity.infrastructure.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.authoritypro.platform.identity.application.SessionDirectory.Inventory;
import com.authoritypro.platform.identity.application.SessionDirectory.Outcome;
import com.authoritypro.platform.identity.application.SessionDirectory.Summary;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.MapSession;

class JdbcSessionLimiterTest {
    private final Map<String, MapSession> sessions = new LinkedHashMap<>();
    private final JdbcSessionLimiter limiter = new JdbcSessionLimiter(new FakeRepository());

    @Test
    void listsOnlyTheCallersSessionsNewestFirst() {
        session("a", "user-1", "2026-11-01T10:00:00Z");
        session("b", "user-1", "2026-11-02T10:00:00Z");
        session("c", "user-2", "2026-11-03T10:00:00Z");

        Inventory inventory = limiter.list("user-1", "b");

        assertEquals(2, inventory.sessions().size());
        assertEquals(referenceOf("b"), newestReference(inventory, "2026-11-02T10:00:00Z"));
        assertTrue(inventory.sessions().getFirst().current());
        assertFalse(inventory.sessions().getLast().current());
        assertTrue(inventory.sessions().stream()
                .allMatch(summary -> summary.reference().matches("[0-9a-f]{64}")));
    }

    @Test
    void revokingAnotherSessionRemovesOnlyThatSession() {
        session("a", "user-1", "2026-11-01T10:00:00Z");
        session("b", "user-1", "2026-11-02T10:00:00Z");
        String reference = referenceOf("a");

        assertEquals(Outcome.REVOKED, limiter.revoke("user-1", reference, "b"));
        assertNull(sessions.get("a"));
        assertNotNull(sessions.get("b"));
    }

    @Test
    void revokingTheCurrentSessionIsRefused() {
        session("a", "user-1", "2026-11-01T10:00:00Z");

        assertEquals(Outcome.CURRENT, limiter.revoke("user-1", referenceOf("a"), "a"));
        assertNotNull(sessions.get("a"));
    }

    @Test
    void aReferenceOfAnotherAccountIsNeverResolved() {
        session("a", "user-1", "2026-11-01T10:00:00Z");
        session("b", "user-2", "2026-11-02T10:00:00Z");

        assertEquals(Outcome.UNKNOWN, limiter.revoke("user-1", referenceOf("b"), "a"));
        assertNotNull(sessions.get("b"));
    }

    private String newestReference(Inventory inventory, String created) {
        return inventory.sessions().stream()
                .filter(summary -> summary.created().equals(Instant.parse(created)))
                .map(Summary::reference)
                .findFirst()
                .orElseThrow();
    }

    private static String referenceOf(String id) {
        return JdbcSessionLimiter.reference(id);
    }

    private void session(String id, String principal, String created) {
        MapSession session = new MapSession(id);
        session.setAttribute(FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME, principal);
        session.setCreationTime(Instant.parse(created));
        session.setLastAccessedTime(Instant.parse(created).plusSeconds(60));
        sessions.put(id, session);
    }

    private final class FakeRepository implements FindByIndexNameSessionRepository<MapSession> {
        @Override
        public MapSession createSession() {
            return new MapSession();
        }

        @Override
        public void save(MapSession session) {
            sessions.put(session.getId(), session);
        }

        @Override
        public MapSession findById(String id) {
            return sessions.get(id);
        }

        @Override
        public void deleteById(String id) {
            sessions.remove(id);
        }

        @Override
        public Map<String, MapSession> findByPrincipalName(String principalName) {
            return findByIndexNameAndIndexValue(
                    FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME, principalName);
        }

        @Override
        public Map<String, MapSession> findByIndexNameAndIndexValue(String indexName, String indexValue) {
            Map<String, MapSession> found = new LinkedHashMap<>();
            sessions.forEach((id, session) -> {
                if (indexValue.equals(session.getAttribute(indexName))) found.put(id, session);
            });
            return found;
        }
    }
}
