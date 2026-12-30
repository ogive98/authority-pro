package com.authoritypro.launch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.authoritypro.platform.AuthorityProApplication;
import com.authoritypro.platform.AuthorityProApplication.SkeletonSettings;
import com.authoritypro.platform.runtime.infrastructure.persistence.LocalDatabase;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalDatabaseInputTest {
    @TempDir
    Path tempDir;

    @Test
    void acceptsOneBoundedUtf8LineAndEofWithoutTrimming() {
        for (String terminator : new String[] {"\n", "\r\n"}) {
            for (String password : new String[] {" private-input ", "x".repeat(256), "é".repeat(128)}) {
                assertThat(LocalDatabase.readPassword(input(password + terminator)))
                        .isEqualTo(password);
            }
        }
    }

    @Test
    void refusesMissingOverlongMultilineOrMalformedSecretsWithoutRetainingTheCause() {
        for (String text : new String[] {
            "",
            "\n",
            "\r\n",
            "private-input",
            "x".repeat(257) + "\n",
            "é".repeat(129) + "\n",
            "private-input\nextra",
            "private-input\n\n",
            "private-input\rwrong\n",
            "private-input\0\n"
        }) {
            assertThatThrownBy(() -> LocalDatabase.readPassword(input(text)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("DATABASE_STARTUP_REFUSED")
                    .hasNoCause();
        }
        assertThatThrownBy(() -> LocalDatabase.readPassword(new ByteArrayInputStream(new byte[] {(byte) 0xc3, 10})))
                .hasMessage("DATABASE_STARTUP_REFUSED")
                .hasNoCause();
        assertThatThrownBy(() -> LocalDatabase.readPassword(new InputStream() {
                    @Override
                    public int read() throws IOException {
                        throw new IOException("private-input");
                    }
                }))
                .hasMessage("DATABASE_STARTUP_REFUSED")
                .hasNoCause();
    }

    @Test
    void overlongInputStopsAfterTheFirstExcessByteWithoutUnboundedBuffering() {
        int[] reads = {0};
        var endless = new InputStream() {
            @Override
            public int read() {
                if (++reads[0] > 257) {
                    throw new AssertionError("Reader exceeded its byte bound");
                }
                return 'x';
            }
        };
        assertThatThrownBy(() -> LocalDatabase.readPassword(endless)).hasMessage("DATABASE_STARTUP_REFUSED");
        assertThat(reads[0]).isEqualTo(257);
    }

    @Test
    void targetAllowlistAndSecretValidationRunBeforeConstructingAPool() {
        for (String database :
                new String[] {"postgres", "authority_pro?user=private-input", "private-input", "", null}) {
            assertThatThrownBy(() -> LocalDatabase.runtimeDataSource(database, "private-input"))
                    .hasMessage("DATABASE_STARTUP_REFUSED")
                    .hasNoCause();
            assertThatThrownBy(() -> LocalDatabase.migrationDataSource(database, "private-input"))
                    .hasMessage("DATABASE_STARTUP_REFUSED")
                    .hasNoCause();
        }
        for (String password : new String[] {"", null, "x".repeat(257), "private-input\n", "private-input\r", "\0"}) {
            assertThatThrownBy(() -> LocalDatabase.createRuntime(password))
                    .hasMessage("DATABASE_STARTUP_REFUSED")
                    .hasNoCause();
            assertThatThrownBy(() -> LocalDatabase.migrate(password))
                    .hasMessage("DATABASE_STARTUP_REFUSED")
                    .hasNoCause();
        }
    }

    @Test
    void acceptsBoundCredentialFilesWithOptionalSingleLineEnding() throws Exception {
        int index = 0;
        for (String content : new String[] {" private-input ", "x".repeat(256), "é".repeat(128)}) {
            for (String ending : new String[] {"", "\n", "\r\n"}) {
                Path file = Files.writeString(
                        tempDir.resolve("credential-" + (index++) + ".txt"), content + ending, StandardCharsets.UTF_8);
                assertThat(LocalDatabase.readCredentialFile(file.toString())).isEqualTo(content);
            }
        }
    }

    @Test
    void refusesMissingRelativeDirectoryMalformedOrOversizedCredentialFilesWithoutEcho() throws Exception {
        Path missing = tempDir.resolve("private-input-missing.txt");
        Path directory = Files.createDirectory(tempDir.resolve("private-input-dir"));
        Path badUtf8 = tempDir.resolve("bad-utf8.txt");
        Files.write(badUtf8, new byte[] {(byte) 0xc3, 10});
        Path multiline =
                Files.writeString(tempDir.resolve("multiline.txt"), "private-input\nsecond", StandardCharsets.UTF_8);
        Path carriage =
                Files.writeString(tempDir.resolve("carriage.txt"), "private-input\rsecond", StandardCharsets.UTF_8);
        Path nul = Files.writeString(tempDir.resolve("nul.txt"), "private-input\0", StandardCharsets.UTF_8);
        Path overlong = Files.writeString(tempDir.resolve("overlong.txt"), "x".repeat(4097), StandardCharsets.UTF_8);
        Path empty = Files.writeString(tempDir.resolve("empty.txt"), "", StandardCharsets.UTF_8);
        Path blank = Files.writeString(tempDir.resolve("blank.txt"), "\n", StandardCharsets.UTF_8);
        for (String value : new String[] {
            null,
            "",
            "  ",
            "private-input",
            missing.toString(),
            directory.toString(),
            badUtf8.toString(),
            multiline.toString(),
            carriage.toString(),
            nul.toString(),
            overlong.toString(),
            empty.toString(),
            blank.toString()
        }) {
            assertThatThrownBy(() -> LocalDatabase.readCredentialFile(value))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("DATABASE_STARTUP_REFUSED")
                    .hasNoCause();
        }
    }

    @Test
    void stagingRuntimeRefusesUnsafeCoordinatesAndLocalPoolsRefuseTheStagingDatabase() throws Exception {
        Path credential =
                Files.writeString(tempDir.resolve("runtime-password.txt"), "private-input\n", StandardCharsets.UTF_8);
        for (String host : new String[] {"10.0.0.1", "localhost", "", null}) {
            assertThatThrownBy(() -> LocalDatabase.stagingRuntime(host, 5432, credential.toString()))
                    .hasMessage("DATABASE_STARTUP_REFUSED")
                    .hasNoCause();
        }
        for (int port : new int[] {-1, 0, 65536, Integer.MAX_VALUE}) {
            assertThatThrownBy(
                            () -> LocalDatabase.stagingRuntime(LocalDatabase.STAGING_HOST, port, credential.toString()))
                    .hasMessage("DATABASE_STARTUP_REFUSED")
                    .hasNoCause();
        }
        for (String file : new String[] {
            null, "", "private-input", tempDir.resolve("missing").toString()
        }) {
            assertThatThrownBy(() -> LocalDatabase.stagingRuntime(LocalDatabase.STAGING_HOST, 5432, file))
                    .hasMessage("DATABASE_STARTUP_REFUSED")
                    .hasNoCause();
        }
        for (String password : new String[] {"private-input", "x".repeat(257)}) {
            assertThatThrownBy(() -> LocalDatabase.runtimeDataSource(LocalDatabase.STAGING_DATABASE, password))
                    .hasMessage("DATABASE_STARTUP_REFUSED")
                    .hasNoCause();
            assertThatThrownBy(() -> LocalDatabase.provisionerDataSource(LocalDatabase.STAGING_DATABASE, password))
                    .hasMessage("DATABASE_STARTUP_REFUSED")
                    .hasNoCause();
            assertThatThrownBy(() -> LocalDatabase.migrationDataSource(LocalDatabase.STAGING_DATABASE, password))
                    .hasMessage("DATABASE_STARTUP_REFUSED")
                    .hasNoCause();
        }
    }

    @Test
    void dependencyFailuresAreReplacedInsteadOfWrapped() throws Exception {
        var source = mock(DataSource.class);
        when(source.getConnection()).thenThrow(new SQLException("private-input SELECT secret", "28000"));
        assertThatThrownBy(() -> LocalDatabase.verifyRuntime(source))
                .hasMessage("DATABASE_STARTUP_REFUSED")
                .hasNoCause();
        assertThatThrownBy(() -> LocalDatabase.flyway(source))
                .hasMessage("DATABASE_STARTUP_REFUSED")
                .hasNoCause();
    }

    @Test
    void stagingBootstrapRefusesUnsafeCoordinatesAndSecretsBeforeConnecting() {
        for (int port : new int[] {-1, 0, 65536, Integer.MAX_VALUE}) {
            assertThatThrownBy(() -> LocalDatabase.migrateStaging(port, "private-input"))
                    .hasMessage("DATABASE_STARTUP_REFUSED")
                    .hasNoCause();
            assertThatThrownBy(() -> LocalDatabase.verifyStaging(port, "private-input"))
                    .hasMessage("DATABASE_STARTUP_REFUSED")
                    .hasNoCause();
        }
        for (String password : new String[] {"", null, "x".repeat(257), "private-input\n", "private-input\r", "\0"}) {
            assertThatThrownBy(() -> LocalDatabase.migrateStaging(5434, password))
                    .hasMessage("DATABASE_STARTUP_REFUSED")
                    .hasNoCause();
            assertThatThrownBy(() -> LocalDatabase.verifyStaging(5434, password))
                    .hasMessage("DATABASE_STARTUP_REFUSED")
                    .hasNoCause();
        }
    }

    @Test
    void migrationCannotBeStartedAsASpringApplication() {
        for (SkeletonSettings.Mode mode : new SkeletonSettings.Mode[] {
            SkeletonSettings.Mode.MIGRATE_LOCAL,
            SkeletonSettings.Mode.MIGRATE_STAGING_LOCAL,
            SkeletonSettings.Mode.VERIFY_STAGING_LOCAL
        }) {
            assertThatThrownBy(() -> AuthorityProApplication.application(new SkeletonSettings(mode)))
                    .hasMessage("MIGRATION_CONTEXT_FORBIDDEN");
        }
    }

    private static InputStream input(String value) {
        return new ByteArrayInputStream(value.getBytes(StandardCharsets.UTF_8));
    }
}
