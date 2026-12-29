package com.authoritypro.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import com.authoritypro.controlcenter.RefreshResult;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.BootstrapRefreshPolicy;
import com.authoritypro.platform.runtime.infrastructure.bootstrap.BootstrapRefreshPolicy.Decision;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class BootstrapRefreshPolicyTest {
    private static final Instant NOW = Instant.parse("2026-12-29T10:00:00Z");

    private static RefreshResult failure(String reason) {
        return RefreshResult.failure(reason, "", null, false, null);
    }

    @Test
    void classifiesSuccessRevocationClockSkewAndRetryableFailures() {
        RefreshResult ok = new RefreshResult(true, null, "", 200, false, null, null);
        assertThat(BootstrapRefreshPolicy.classify(ok)).isEqualTo(Decision.SCHEDULE);
        assertThat(BootstrapRefreshPolicy.classify(null)).isEqualTo(Decision.SCHEDULE);
        assertThat(BootstrapRefreshPolicy.classify(failure("NETWORK_ERROR"))).isEqualTo(Decision.SCHEDULE);
        assertThat(BootstrapRefreshPolicy.classify(failure("HTTP_503"))).isEqualTo(Decision.SCHEDULE);
        assertThat(BootstrapRefreshPolicy.classify(failure("KEY_HISTORY_INVALID")))
                .isEqualTo(Decision.SCHEDULE);
        for (String purge : new String[] {
            "CC.INSTALLATION_REVOKED", "CC.INSTALLATION_UNKNOWN", "CC.INSTANCE_INACTIVE", "CC.CUSTOMER_INACTIVE"
        }) {
            assertThat(BootstrapRefreshPolicy.classify(failure(purge))).isEqualTo(Decision.STOP_REVOKED);
        }
        assertThat(BootstrapRefreshPolicy.classify(failure("CC.SIGNATURE_TIMESTAMP_SKEW")))
                .isEqualTo(Decision.PAUSE_CLOCK_SKEW);
        assertThat(BootstrapRefreshPolicy.classify(failure("CC.SIGNATURE_INVALID")))
                .isEqualTo(Decision.SCHEDULE);
    }

    @Test
    void successDelayTargetsRefreshAfterWithFloorAndJitter() {
        assertThat(BootstrapRefreshPolicy.successDelay(NOW.plusSeconds(300), NOW, 20))
                .isEqualTo(Duration.ofSeconds(320));
        assertThat(BootstrapRefreshPolicy.successDelay(NOW.plusSeconds(300), NOW, 0))
                .isEqualTo(Duration.ofSeconds(300));
        assertThat(BootstrapRefreshPolicy.successDelay(NOW.plusSeconds(30), NOW, 0))
                .isEqualTo(Duration.ofSeconds(60));
        assertThat(BootstrapRefreshPolicy.successDelay(NOW.minusSeconds(90), NOW, 5))
                .isEqualTo(Duration.ofSeconds(65));
        assertThat(BootstrapRefreshPolicy.successDelay(null, NOW, 0)).isEqualTo(Duration.ofSeconds(60));
        assertThat(BootstrapRefreshPolicy.successDelay(NOW.plusSeconds(300), null, 0))
                .isEqualTo(Duration.ofSeconds(60));
    }

    @Test
    void jitterIsClampedBetweenZeroAndSixtySeconds() {
        assertThat(BootstrapRefreshPolicy.successDelay(NOW.plusSeconds(300), NOW, -10))
                .isEqualTo(Duration.ofSeconds(300));
        assertThat(BootstrapRefreshPolicy.successDelay(NOW.plusSeconds(300), NOW, 999))
                .isEqualTo(Duration.ofSeconds(360));
        assertThat(BootstrapRefreshPolicy.clampJitter(0)).isZero();
        assertThat(BootstrapRefreshPolicy.clampJitter(60)).isEqualTo(60);
        assertThat(BootstrapRefreshPolicy.clampJitter(-1)).isZero();
        assertThat(BootstrapRefreshPolicy.clampJitter(61)).isEqualTo(60);
    }

    @Test
    void failureBackoffFollowsOneFiveFifteenSixtyMinutes() {
        assertThat(BootstrapRefreshPolicy.failureDelay(0, NOW, null)).isEqualTo(Duration.ofMinutes(1));
        assertThat(BootstrapRefreshPolicy.failureDelay(1, NOW, null)).isEqualTo(Duration.ofMinutes(1));
        assertThat(BootstrapRefreshPolicy.failureDelay(2, NOW, null)).isEqualTo(Duration.ofMinutes(5));
        assertThat(BootstrapRefreshPolicy.failureDelay(3, NOW, null)).isEqualTo(Duration.ofMinutes(15));
        assertThat(BootstrapRefreshPolicy.failureDelay(4, NOW, null)).isEqualTo(Duration.ofMinutes(60));
        assertThat(BootstrapRefreshPolicy.failureDelay(9, NOW, null)).isEqualTo(Duration.ofMinutes(60));
    }

    @Test
    void failureBackoffIsCappedBeforeTheOpenOfflineWindow() {
        assertThat(BootstrapRefreshPolicy.failureDelay(2, NOW, NOW.plusSeconds(30)))
                .isEqualTo(Duration.ofSeconds(30));
        assertThat(BootstrapRefreshPolicy.failureDelay(4, NOW, NOW.plus(Duration.ofMinutes(10))))
                .isEqualTo(Duration.ofMinutes(10));
        assertThat(BootstrapRefreshPolicy.failureDelay(2, NOW, NOW.plus(Duration.ofMinutes(30))))
                .isEqualTo(Duration.ofMinutes(5));
        assertThat(BootstrapRefreshPolicy.failureDelay(2, NOW, NOW.minusSeconds(1)))
                .isEqualTo(Duration.ofMinutes(5));
        assertThat(BootstrapRefreshPolicy.failureDelay(2, NOW, NOW)).isEqualTo(Duration.ofMinutes(5));
    }
}
