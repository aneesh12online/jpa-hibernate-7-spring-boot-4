package dev.bookshop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.bookshop.support.IntegrationTest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class Ch21MigrationsTest extends IntegrationTest {

    @Test
    void flywayAppliedEveryMigrationInOrder() {
        List<String> versions = jdbc.queryForList(
                "select version from flyway_schema_history where success order by installed_rank", String.class);
        assertThat(versions).containsExactly("1", "2");
    }

    @Test
    void theConstraintAddedByV2RejectsBadData() {
        seed.catalogue(1, 1, 0);
        Long bookId = jdbc.queryForObject("select id from book", Long.class);
        assertThatThrownBy(() -> jdbc.update(
                "insert into review(id, book_id, reviewer, rating, comment) values (9999, ?, 'x', 9, 'bad')", bookId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void explainShowsTheIndexOnTheForeignKeyIsUsed() {
        seed.catalogue(50, 20, 0);          // 1000 books
        jdbc.execute("analyze book");
        List<String> plan = jdbc.queryForList(
                "explain select * from book where author_id = (select min(id) from author)", String.class);
        System.out.println("EXPLAIN:\n" + String.join("\n", plan));
        assertThat(String.join("\n", plan)).contains("idx_book_author");
    }
}
