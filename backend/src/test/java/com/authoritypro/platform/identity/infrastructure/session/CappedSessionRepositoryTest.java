package com.authoritypro.platform.identity.infrastructure.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.MapSession;
import org.springframework.transaction.support.TransactionOperations;

/** The approved eight-hour lifetime is enforced on the common session lookup, not one route. */
class CappedSessionRepositoryTest {
    private static final Instant NOW = Instant.parse("2026-12-04T12:00:00Z");

    private final Map<String, MapSession> sessions = new LinkedHashMap<>();
    private final CappedSessionRepository repository = new CappedSessionRepository(
            mock(DataSource.class),
            new FakeRepository(),
            mock(TransactionOperations.class),
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void recentActivityDoesNotExtendTheCreationDeadline() {
        MapSession session = session("old", Duration.ofHours(9));
        session.setLastAccessedTime(NOW.minusSeconds(1));

        assertNull(repository.findById("old"));
        assertFalse(sessions.containsKey("old"));
    }

    @Test
    void exactlyEightHoursIsAlreadyExpired() {
        session("boundary", Duration.ofHours(8));

        assertNull(repository.findById("boundary"));
        assertTrue(sessions.isEmpty());
    }

    @Test
    void aYoungSessionRemainsAvailable() {
        MapSession session = session("active", Duration.ofHours(7).plusMinutes(59));

        assertSame(session, repository.findById("active"));
        assertTrue(sessions.containsKey("active"));
    }

    @Test
    void aMissingSessionIsNeverDeleted() {
        assertNull(repository.findById("absent"));
        assertTrue(sessions.isEmpty());
    }

    @Test
    void aYoungSessionKeepsItsOriginalCreationTime() {
        MapSession session = session("young", Duration.ofMinutes(5));

        assertSame(session, repository.findById("young"));
        assertEquals(NOW.minus(Duration.ofMinutes(5)), session.getCreationTime());
    }

    private MapSession session(String id, Duration age) {
        MapSession session = new MapSession(id);
        session.setCreationTime(NOW.minus(age));
        session.setLastAccessedTime(NOW.minus(age));
        sessions.put(id, session);
        return session;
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
