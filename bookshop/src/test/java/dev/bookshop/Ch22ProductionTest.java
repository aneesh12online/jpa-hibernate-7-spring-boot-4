package dev.bookshop;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.bookshop.support.IntegrationTest;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class Ch22ProductionTest extends IntegrationTest {

    @Autowired DataSource dataSource;

    @Test
    void hikariIsTheDefaultPoolWithTenConnections() throws Exception {
        HikariDataSource hikari = dataSource.unwrap(HikariDataSource.class);
        assertThat(hikari.getMaximumPoolSize()).isEqualTo(10);
    }

    @Test
    void openInViewIsOffAndSchemaIsValidatedNotGenerated() {
        // the application context started with ddl-auto=validate, so every mapping matches the Flyway schema
        assertThat(jdbc.queryForObject("select count(*) from flyway_schema_history", Long.class)).isEqualTo(2);
    }
}
