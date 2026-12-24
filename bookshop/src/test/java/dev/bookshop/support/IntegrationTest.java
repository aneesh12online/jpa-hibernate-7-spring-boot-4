package dev.bookshop.support;

import dev.bookshop.BookshopApplication;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** Base class: a full Spring Boot context against a real PostgreSQL, with empty tables before each test. */
@SpringBootTest(classes = BookshopApplication.class)
public abstract class IntegrationTest {

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected QueryCounter queries;

    @Autowired
    protected SeedData seed;

    @BeforeEach
    void cleanDatabase() {
        jdbc.execute("""
            truncate table order_line, orders, customer, stock, book_category, review,
                           book, category, author, payment, account, shift, job, audit_note
            """);
        queries.clearSecondLevelCache();
    }
}
