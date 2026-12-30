package com.authoritypro.platform.runtime.infrastructure.persistence;

import com.authoritypro.platform.AuthorityProApplication.DatabaseBootstrap;
import com.zaxxer.hikari.HikariDataSource;
import java.io.InputStream;

public final class LocalDatabaseBootstrap implements DatabaseBootstrap {
    @Override
    public HikariDataSource runtime(InputStream input) {
        return LocalDatabase.createRuntime(LocalDatabase.readPassword(input));
    }

    @Override
    public HikariDataSource stagingRuntime(String host, int port, String credentialFile) {
        return LocalDatabase.stagingRuntime(host, port, credentialFile);
    }

    @Override
    public int migrate(InputStream input) {
        return LocalDatabase.migrate(LocalDatabase.readPassword(input));
    }

    @Override
    public int migrateStaging(int port, InputStream input) {
        return LocalDatabase.migrateStaging(port, LocalDatabase.readPassword(input));
    }

    @Override
    public void verifyStaging(int port, InputStream input) {
        LocalDatabase.verifyStaging(port, LocalDatabase.readPassword(input));
    }

    @Override
    public String[] provisionerSecrets(InputStream input) {
        return LocalDatabase.readSecrets(input, 3);
    }

    @Override
    public String[] lifecycleSecrets(InputStream input) {
        return LocalDatabase.readSecrets(input, 2);
    }

    @Override
    public String[] resetSecrets(InputStream input) {
        return LocalDatabase.readSecrets(input, 4);
    }

    @Override
    public String[] sessionRevocationSecrets(InputStream input) {
        return LocalDatabase.readSecrets(input, 2);
    }

    @Override
    public HikariDataSource provisioner(String password) {
        return LocalDatabase.provisionerDataSource(LocalDatabase.selectedDatabase(), password);
    }
}
