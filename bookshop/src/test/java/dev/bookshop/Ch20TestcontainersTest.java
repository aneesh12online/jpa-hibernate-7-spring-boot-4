package dev.bookshop;

import static org.assertj.core.api.Assertions.assertThat;

import dev.bookshop.domain.Author;
import dev.bookshop.repo.AuthorRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Starts a throw-away PostgreSQL in Docker. The test is skipped automatically on machines
 * without a Docker engine, so the build stays green there.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
class Ch20TestcontainersTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired AuthorRepository authors;

    @Test
    void flywayRunsAgainstAFreshContainerAndTheRepositoryWorks() {
        authors.save(new Author("Container", "US"));
        assertThat(authors.count()).isEqualTo(1);
    }
}
