package com.authoritypro.openapi;

import static org.assertj.core.api.Assertions.assertThat;

import com.authoritypro.platform.AuthorityProApplication;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springdoc.webmvc.api.OpenApiWebMvcResource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.datasource.AbstractDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.annotation.DirtiesContext;
import org.yaml.snakeyaml.Yaml;

/**
 * The committed contract in docs/ describes the implemented /api/v1 surface. This
 * test regenerates the document from the real controllers and fails when a path or
 * HTTP method is added, moved or removed on one side only. The /api/v1 components
 * only exist with a runtime datasource, so a refused connection stub enables them
 * without ever opening a database connection. Descriptions, status codes and payload
 * schemas stay hand-curated and are not compared here.
 */
@SpringBootTest(
        classes = {OpenApiContractDriftTest.NoDatabaseDataSource.class, AuthorityProApplication.class},
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
            "spring.config.location=classpath:/authority-skeleton.properties",
            "springdoc.api-docs.enabled=true",
            "springdoc.show-actuator=false",
            "springdoc.paths-to-match=/api/v1/**"
        })
@DirtiesContext
class OpenApiContractDriftTest {
    private static final Path COMMITTED =
            Path.of("..", "docs", "15-FOUNDATION-9.5", "phase-2", "openapi", "authority-pro-v1.yaml");
    private static final List<String> METHODS = List.of("get", "post", "put", "patch", "delete", "head", "options");

    @Autowired
    OpenApiWebMvcResource resource;

    @Test
    void generatedDocumentMatchesCommittedPathsAndMethodsWithoutDatabase() throws Exception {
        byte[] bytes =
                resource.openapiJson(new MockHttpServletRequest("GET", "/v3/api-docs"), "/v3/api-docs", Locale.ROOT);
        JsonNode generatedDocument = new ObjectMapper().readTree(bytes);
        Files.write(Path.of("target", "openapi-generated.json"), bytes);
        Set<String> generated = generatedOperations(generatedDocument.path("paths"));

        assertThat(COMMITTED).isRegularFile();
        Set<String> committed;
        try (Reader reader = Files.newBufferedReader(COMMITTED)) {
            committed = committedOperations(new Yaml().load(reader));
        }

        assertThat(committed)
                .hasSize(13)
                .contains(
                        "GET /api/v1/auth/csrf",
                        "POST /api/v1/auth/login",
                        "POST /api/v1/auth/logout",
                        "GET /api/v1/auth/me",
                        "GET /api/v1/auth/sessions",
                        "POST /api/v1/auth/sessions/revoke",
                        "POST /api/v1/auth/sessions/revoke-others",
                        "GET /api/v1/auth/oidc/availability",
                        "GET /api/v1/auth/oidc/start",
                        "GET /api/v1/auth/oidc/callback",
                        "GET /api/v1/access/bootstrap",
                        "GET /api/v1/platform/inventory",
                        "GET /api/v1/audit/tenant-records");
        assertThat(generated)
                .as("Generated operations must equal the committed contract")
                .containsExactlyInAnyOrderElementsOf(committed);
        assertThat(generated).allMatch(operation -> operation.split(" ", 2)[1].startsWith("/api/v1/"));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class NoDatabaseDataSource {
        @Bean
        DataSource dataSource() {
            return new AbstractDataSource() {
                @Override
                public Connection getConnection() throws SQLException {
                    throw new SQLException("Contract drift test must not open a connection");
                }

                @Override
                public Connection getConnection(String username, String password) throws SQLException {
                    throw new SQLException("Contract drift test must not open a connection");
                }
            };
        }
    }

    private static Set<String> generatedOperations(JsonNode paths) {
        Set<String> operations = new LinkedHashSet<>();
        for (Iterator<Map.Entry<String, JsonNode>> entries = paths.fields(); entries.hasNext(); ) {
            Map.Entry<String, JsonNode> path = entries.next();
            for (String method : METHODS) {
                if (path.getValue().has(method)) {
                    operations.add(method.toUpperCase(Locale.ROOT) + " " + path.getKey());
                }
            }
        }
        return operations;
    }

    @SuppressWarnings("unchecked")
    private static Set<String> committedOperations(Object document) {
        Map<String, Object> paths = (Map<String, Object>) ((Map<String, Object>) document).get("paths");
        Set<String> operations = new LinkedHashSet<>();
        for (Map.Entry<String, Object> path : paths.entrySet()) {
            Map<String, Object> item = (Map<String, Object>) path.getValue();
            List<String> found = new ArrayList<>();
            for (String method : METHODS) {
                if (item.containsKey(method)) {
                    found.add(method.toUpperCase(Locale.ROOT) + " " + path.getKey());
                }
            }
            operations.addAll(found);
        }
        return operations;
    }
}
