package dev.bookshop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.bookshop.domain.*;
import dev.bookshop.repo.*;
import dev.bookshop.support.IntegrationTest;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.hibernate.LazyInitializationException;
import org.hibernate.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/** 20 authors x 3 books = 60 books, 2 reviews each. */
class Ch11to13FetchingTest extends IntegrationTest {

    @Autowired BookRepository books;
    @Autowired AuthorRepository authors;
    @Autowired EntityManager em;
    @Autowired TransactionTemplate tx;

    @BeforeEach
    void data() {
        seed.catalogue(20, 3, 2);
    }

    // ---- Chapter 11: measuring ----

    @Test
    void statisticsCountsStatementsAndEntityLoads() {
        queries.reset();
        tx.executeWithoutResult(s -> books.findAll());
        assertThat(queries.count()).isEqualTo(1);
        assertThat(queries.statistics().getEntityLoadCount()).isEqualTo(60);
    }

    // ---- Chapter 12: N+1 ----

    @Test
    void theClassicNPlusOne() {
        long statements = queries.measure(() -> tx.executeWithoutResult(s -> {
            for (Book book : books.findAll()) {
                book.getAuthor().getName();
            }
        }));
        assertThat(statements).isEqualTo(1 + 20);           // one query for books, one per author
    }

    @Test
    void joinFetchFixesItInOneStatement() {
        long statements = queries.measure(() -> tx.executeWithoutResult(s -> {
            for (Book book : books.findAllWithAuthor()) {
                book.getAuthor().getName();
            }
        }));
        assertThat(statements).isEqualTo(1);
    }

    @Test
    void entityGraphFixesItToo() {
        long statements = queries.measure(() -> tx.executeWithoutResult(s -> {
            for (Book book : books.findByStatus(BookStatus.PUBLISHED)) {
                book.getAuthor().getName();
            }
        }));
        assertThat(statements).isEqualTo(1);
    }

    @Test
    void batchFetchingTurnsNIntoNOverBatchSize() {
        long statements = queries.measure(() -> tx.executeWithoutResult(s -> {
            em.unwrap(Session.class).setFetchBatchSize(10);
            for (Book book : books.findAll()) {
                book.getAuthor().getName();
            }
        }));
        assertThat(statements).isEqualTo(1 + 2);            // 20 authors / batches of 10
    }

    @Test
    void collectionNPlusOneAndItsCures() {
        long naive = queries.measure(() -> tx.executeWithoutResult(s -> {
            for (Book book : books.findAll()) {
                book.getReviews().size();
            }
        }));
        long fetched = queries.measure(() -> tx.executeWithoutResult(s -> {
            for (Book book : books.findWithReviews(BookStatus.PUBLISHED)) {
                book.getReviews().size();
            }
        }));
        long batched = queries.measure(() -> tx.executeWithoutResult(s -> {
            em.unwrap(Session.class).setFetchBatchSize(30);
            for (Book book : books.findAll()) {
                book.getReviews().size();
            }
        }));
        assertThat(naive).isEqualTo(1 + 60);
        assertThat(fetched).isEqualTo(1);
        assertThat(batched).isEqualTo(1 + 2);
    }

    @Test
    void pagingWithACollectionFetchIsDoneInTwoSteps() {
        long statements = queries.measure(() -> tx.executeWithoutResult(s -> {
            List<Long> ids = books.findIdsByStatus(BookStatus.PUBLISHED, org.springframework.data.domain.Limit.of(10));
            List<Book> page = books.findWithReviewsByIds(ids);
            assertThat(page).hasSize(10);
            page.forEach(b -> assertThat(b.getReviews()).hasSize(2));
        }));
        assertThat(statements).isEqualTo(2);
    }

    @Test
    void subselectFetchLoadsEveryCollectionInOneExtraStatement() {
        long statements = queries.measure(() -> tx.executeWithoutResult(s -> {
            for (Author author : authors.findAll()) {
                author.getBooks().size();                   // @Fetch(SUBSELECT) on Author.books
            }
        }));
        assertThat(statements).isEqualTo(2);
    }

    @Test
    void entityGraphCanFetchTwoAssociationsInOneStatement() {
        // author is single-valued and categories is a Set, so the join does not multiply rows by two bags.
        long statements = queries.measure(() -> tx.executeWithoutResult(s -> {
            List<Book> result = books.findAllWithAuthorAndCategories();
            result.forEach(b -> b.getCategories().size());
        }));
        assertThat(statements).isEqualTo(1);
    }

    // ---- Chapter 13: lazy loading ----

    @Test
    void lazyLoadingOutsideATransactionFails() {
        Book detached = tx.execute(s -> books.findAll().get(0));
        assertThatThrownBy(() -> detached.getAuthor().getName())
                .isInstanceOf(LazyInitializationException.class);
    }

    @Test
    void dtoFirstDesignNeverNeedsTheSession() {
        List<BookCard> cards = books.findCards();            // no transaction, no entities
        assertThat(cards).hasSize(60).allSatisfy(c -> assertThat(c.authorName()).startsWith("Author"));
    }
}
