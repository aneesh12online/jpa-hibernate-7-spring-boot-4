package dev.bookshop;

import static org.assertj.core.api.Assertions.assertThat;

import dev.bookshop.domain.*;
import dev.bookshop.repo.*;
import dev.bookshop.support.IntegrationTest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.StatelessSession;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Limit;
import org.springframework.transaction.support.TransactionTemplate;

class Ch14to16ScaleTest extends IntegrationTest {

    @Autowired BookRepository books;
    @Autowired AuthorRepository authors;
    @Autowired CategoryRepository categories;
    @Autowired EntityManager em;
    @Autowired EntityManagerFactory emf;
    @Autowired TransactionTemplate tx;

    // ---- Chapter 14: writes ----

    private long insertBooks(int jdbcBatchSize) {
        Author author = tx.execute(s -> authors.save(new Author("Bulk", "US")));
        return queries.measure(() -> tx.executeWithoutResult(s -> {
            em.unwrap(Session.class).setJdbcBatchSize(jdbcBatchSize);
            Author managed = em.getReference(Author.class, author.getId());
            for (int i = 0; i < 1000; i++) {
                Book book = new Book("Bulk " + i + "/" + jdbcBatchSize, "B-" + jdbcBatchSize + "-" + i,
                        BigDecimal.TEN, 2026);
                managed.addBook(book);
                em.persist(book);
            }
        }));
    }

    @Test
    void jdbcBatchingCutsRoundTrips() {
        long unbatched = insertBooks(1);
        long batched = insertBooks(50);
        System.out.println("PREPARED STATEMENTS unbatched=" + unbatched + " batched=" + batched);
        assertThat(batched).isLessThan(unbatched);
        assertThat(jdbc.queryForObject("select count(*) from book", Long.class)).isEqualTo(2000);
    }

    @Test
    void identityIdsDisableInsertBatching() {
        long statements = queries.measure(() -> tx.executeWithoutResult(s -> {
            for (int i = 0; i < 1000; i++) {
                em.persist(new AuditNote("note " + i));
            }
        }));
        System.out.println("PREPARED STATEMENTS identity=" + statements);
        assertThat(statements).isGreaterThanOrEqualTo(1000);
    }

    @Test
    void flushAndClearKeepsTheContextSmallInALongLoop() {
        Author author = tx.execute(s -> authors.save(new Author("Loop", "US")));
        long maxManaged = tx.execute(s -> {
            Author managed = em.getReference(Author.class, author.getId());
            long largest = 0;
            for (int i = 0; i < 500; i++) {
                Book book = new Book("Loop " + i, "L-" + i, BigDecimal.ONE, 2026);
                managed.addBook(book);
                em.persist(book);
                if (i % 50 == 49) {
                    em.flush();
                    largest = Math.max(largest, em.unwrap(Session.class).getStatistics().getEntityCount());
                    em.clear();
                    managed = em.getReference(Author.class, author.getId());
                }
            }
            return largest;
        });
        assertThat(jdbc.queryForObject("select count(*) from book", Long.class)).isEqualTo(500);
        assertThat(maxManaged).isLessThanOrEqualTo(51);      // never more than one batch plus the author
    }

    @Test
    void statelessSessionInsertsInBulk() {
        List<Category> list = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            list.add(new Category("cat-" + i));
        }
        SessionFactory sf = emf.unwrap(SessionFactory.class);
        queries.reset();
        try (StatelessSession session = sf.openStatelessSession()) {
            session.getTransaction().begin();
            session.insertMultiple(list);
            session.getTransaction().commit();
        }
        System.out.println("PREPARED STATEMENTS insertMultiple=" + queries.count());
        assertThat(jdbc.queryForObject("select count(*) from category", Long.class)).isEqualTo(1000);
    }

    @Test
    void bulkUpdateIsOneStatementAndSkipsVersioning() {
        seed.catalogue(2, 5, 0);
        long versionBefore = jdbc.queryForObject("select sum(version) from book", Long.class);
        long statements = queries.measure(() -> tx.executeWithoutResult(s ->
                assertThat(books.raisePrices(new BigDecimal("1.10"), BookStatus.PUBLISHED)).isEqualTo(10)));
        assertThat(statements).isEqualTo(1);
        long versionAfter = jdbc.queryForObject("select sum(version) from book", Long.class);
        assertThat(versionAfter).isEqualTo(versionBefore);   // bulk updates do not bump @Version
        assertThat(jdbc.queryForObject("select min(price) from book", BigDecimal.class))
                .isEqualByComparingTo("12.10");
    }

    // ---- Chapter 15: caching ----

    @Test
    void secondLevelCacheServesRepeatedReads() {
        Long id = tx.execute(s -> categories.save(new Category("Cached")).getId());
        queries.clearSecondLevelCache();
        tx.executeWithoutResult(s -> categories.findById(id));            // miss, goes to the database
        long statements = queries.measure(() ->
                tx.executeWithoutResult(s -> categories.findById(id)));   // hit
        assertThat(statements).isZero();
        assertThat(queries.statistics().getSecondLevelCacheHitCount()).isEqualTo(1);
    }

    @Test
    void queryCacheNeedsTheSameParametersAndUnchangedTables() {
        tx.executeWithoutResult(s -> categories.saveAll(List.of(new Category("A"), new Category("B"))));
        tx.executeWithoutResult(s -> categories.findAllByOrderByName());   // fills the query cache
        long statements = queries.measure(() ->
                tx.executeWithoutResult(s -> assertThat(categories.findAllByOrderByName()).hasSize(2)));
        assertThat(statements).isZero();
        tx.executeWithoutResult(s -> categories.save(new Category("C")));  // invalidates the cached result
        long afterWrite = queries.measure(() ->
                tx.executeWithoutResult(s -> assertThat(categories.findAllByOrderByName()).hasSize(3)));
        assertThat(afterWrite).isGreaterThanOrEqualTo(1);
    }

    // ---- Chapter 16: pagination at scale ----

    @Test
    void keysetPaginationWalksWithoutOffset() {
        seed.catalogue(10, 10, 0);
        long lastId = 0;
        int seen = 0;
        while (true) {
            List<Book> page = books.findNextPage(lastId, Limit.of(25));
            if (page.isEmpty()) break;
            seen += page.size();
            lastId = page.get(page.size() - 1).getId();
        }
        assertThat(seen).isEqualTo(100);
    }

    @Test
    void streamingKeepsOneRowAtATimeInTheApplication() {
        seed.catalogue(10, 10, 0);
        long count = tx.execute(s -> {
            try (Stream<Book> stream = books.streamByStatus(BookStatus.PUBLISHED)) {
                return stream.peek(em::detach).count();
            }
        });
        assertThat(count).isEqualTo(100);
    }
}
