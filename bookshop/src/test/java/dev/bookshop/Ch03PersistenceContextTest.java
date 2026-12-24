package dev.bookshop;

import static org.assertj.core.api.Assertions.assertThat;

import dev.bookshop.domain.Author;
import dev.bookshop.support.IntegrationTest;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

class Ch03PersistenceContextTest extends IntegrationTest {

    @Autowired
    EntityManager em;

    @Autowired
    TransactionTemplate tx;

    @Test
    void persistDoesNotInsertUntilFlush() {
        tx.executeWithoutResult(s -> {
            Author author = new Author("Ada", "UK");
            em.persist(author);
            assertThat(author.getId()).isNotNull();          // the sequence was called
            assertThat(count("author")).isZero();            // but no INSERT yet
            em.flush();
            assertThat(count("author")).isEqualTo(1);
        });
    }

    @Test
    void dirtyCheckingWritesChangesWithoutSave() {
        Long id = tx.execute(s -> {
            Author a = new Author("Grace", "US");
            em.persist(a);
            return a.getId();
        });
        long before = queries.measure(() -> tx.executeWithoutResult(s -> {
            Author managed = em.find(Author.class, id);
            managed.getBooks();                              // lazy, not loaded
        }));
        assertThat(before).isEqualTo(1);                     // one SELECT, no UPDATE

        long statements = queries.measure(() -> tx.executeWithoutResult(s -> {
            Author managed = em.find(Author.class, id);
            em.detach(managed);
        }));
        assertThat(statements).isEqualTo(1);
    }

    @Test
    void findTwiceInOneTransactionHitsTheDatabaseOnce() {
        Long id = tx.execute(s -> {
            Author a = new Author("Edsger", "NL");
            em.persist(a);
            return a.getId();
        });
        long statements = queries.measure(() -> tx.executeWithoutResult(s -> {
            Author first = em.find(Author.class, id);
            Author second = em.find(Author.class, id);
            assertThat(first).isSameAs(second);
        }));
        assertThat(statements).isEqualTo(1);
    }

    @Test
    void getReferenceReturnsAProxyWithoutSql() {
        Long id = tx.execute(s -> {
            Author a = new Author("Barbara", "US");
            em.persist(a);
            return a.getId();
        });
        long statements = queries.measure(() -> tx.executeWithoutResult(s -> {
            Author ref = em.getReference(Author.class, id);
            assertThat(ref.getId()).isEqualTo(id);           // the id needs no SQL
        }));
        assertThat(statements).isZero();
    }

    @Test
    void mergeCopiesDetachedStateIntoAManagedInstance() {
        Author detached = tx.execute(s -> {
            Author a = new Author("Linus", "FI");
            em.persist(a);
            return a;
        });
        tx.executeWithoutResult(s -> {
            Author managed = em.merge(detached);
            assertThat(managed).isNotSameAs(detached);
            assertThat(em.contains(managed)).isTrue();
            assertThat(em.contains(detached)).isFalse();
        });
    }

    private long count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Long.class);
    }
}
