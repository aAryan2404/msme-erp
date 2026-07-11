package com.msmeerp.erp;

import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Base for every test that needs a real database (Flyway migrations +
 * Hibernate's tenantFilter both only behave correctly against real
 * Postgres - H2 doesn't implement Postgres's row-level filter semantics
 * closely enough to trust for a multi-tenancy guarantee).
 *
 * The container is a single static instance shared across every subclass
 * in one JVM/test run - Testcontainers' "singleton container" pattern -
 * so a suite with many integration test classes pays the ~2-3s container
 * startup cost once, not once per class. It's deliberately never stopped
 * explicitly; Testcontainers' Ryuk reaper container cleans it up when the
 * JVM exits.
 *
 * Tagged "integration" so it can be excluded from a fast local unit-test
 * run (e.g. `mvn test -DexcludedGroups=integration`) on a machine without
 * Docker - see JwtServiceTest/AuthServiceTest/TenantContextTest for the
 * pure unit tests that don't need this base class at all.
 */
@Tag("integration")
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class AbstractIntegrationTest {

    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("msme_erp_test")
                    .withUsername("msme_erp_test")
                    .withPassword("msme_erp_test");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }
}
