package ma.ynshb.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Gives tests their own PostgreSQL, the same version as {@code compose.yaml}. Its connection details replace
 * {@code spring.datasource.*}, so neither {@code .env} nor the development database is used.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    /**
     * Creates the disposable database, started and stopped with the Spring context.
     *
     * @return the container
     */
    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:18");
    }
}
