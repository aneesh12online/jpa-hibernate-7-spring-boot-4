package dev.bookshop;

import static org.assertj.core.api.Assertions.assertThat;

import dev.bookshop.domain.*;
import dev.bookshop.repo.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

/**
 * A repository slice test: only JPA is started, each test runs in a transaction that is rolled back.
 * Replace.NONE keeps the real PostgreSQL configured in application.properties instead of an embedded database.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
class Ch20DataJpaSliceTest {

    @Autowired BookRepository books;
    @Autowired TestEntityManager em;

    @Test
    void savesAndFindsByIsbn() {
        Author author = em.persist(new Author("Slice", "US"));
        Book book = new Book("Slice test", "ISBN-SLICE", new BigDecimal("12.50"), 2026);
        author.addBook(book);
        em.persistAndFlush(book);
        em.clear();

        assertThat(books.findByIsbn("ISBN-SLICE")).get()
                .extracting(Book::getTitle).isEqualTo("Slice test");
    }

    @Test
    void uniqueIsbnIsEnforcedByTheDatabase() {
        Author author = em.persist(new Author("Slice", "US"));
        Book first = new Book("One", "ISBN-DUP", BigDecimal.ONE, 2026);
        Book second = new Book("Two", "ISBN-DUP", BigDecimal.TEN, 2026);
        author.addBook(first);
        author.addBook(second);
        em.persist(first);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> em.persistAndFlush(second))
                .hasMessageContaining("isbn");
    }
}
