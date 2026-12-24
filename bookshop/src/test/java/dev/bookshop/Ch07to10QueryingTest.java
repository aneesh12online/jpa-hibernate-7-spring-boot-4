package dev.bookshop;

import static org.assertj.core.api.Assertions.assertThat;

import dev.bookshop.domain.*;
import dev.bookshop.repo.*;
import dev.bookshop.support.IntegrationTest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.support.TransactionTemplate;

class Ch07to10QueryingTest extends IntegrationTest {

    @Autowired BookRepository books;
    @Autowired EntityManager em;
    @Autowired TransactionTemplate tx;

    @BeforeEach
    void data() {
        seed.catalogue(5, 6, 2);       // 5 authors, 30 books
    }

    // ---- Chapter 7: repositories ----

    @Test
    void derivedQueries() {
        assertThat(books.countByStatus(BookStatus.PUBLISHED)).isEqualTo(30);
        assertThat(books.existsByIsbn("ISBN-1000")).isTrue();
        assertThat(books.findByIsbn("ISBN-1001")).isPresent();
        assertThat(books.findByAuthorNameAndStatus("Author 1", BookStatus.PUBLISHED)).hasSize(6);
        assertThat(books.findInPriceRange(new BigDecimal("11"), new BigDecimal("12"))).hasSize(10);
    }

    @Test
    void pageRunsACountQuerySliceDoesNot() {
        PageRequest request = PageRequest.of(0, 10, Sort.by("title"));
        long withCount = queries.measure(() -> {
            Page<Book> page = books.findByStatus(BookStatus.PUBLISHED, request);
            assertThat(page.getTotalElements()).isEqualTo(30);
            assertThat(page.getTotalPages()).isEqualTo(3);
        });
        long withoutCount = queries.measure(() -> {
            Slice<Book> slice = books.findSliceByStatus(BookStatus.PUBLISHED, request);
            assertThat(slice.hasNext()).isTrue();
            assertThat(slice.getContent()).hasSize(10);
        });
        assertThat(withCount).isEqualTo(2);
        assertThat(withoutCount).isEqualTo(1);
    }

    @Test
    void scrollingWalksTheWholeTable() {
        Window<Book> window = books.findFirst10ByStatusOrderByIdAsc(BookStatus.PUBLISHED, ScrollPosition.keyset());
        int seen = window.size();
        while (window.hasNext()) {
            window = books.findFirst10ByStatusOrderByIdAsc(BookStatus.PUBLISHED, window.positionAt(window.size() - 1));
            seen += window.size();
        }
        assertThat(seen).isEqualTo(30);
    }

    @Test
    void limitIsAMethodParameter() {
        assertThat(books.findByStatusOrderByIdAsc(BookStatus.PUBLISHED, Limit.of(5))).hasSize(5);
    }

    @Autowired StockRepository stocks;

    @Test
    void saveWithAnAssignedIdRunsASelectBeforeTheInsert() {
        Long bookId = books.findAll().get(0).getId();
        long statements = queries.measure(() -> stocks.save(new Stock(bookId, 5)));
        assertThat(statements).isEqualTo(2);                 // merge: select, then insert
    }

    // ---- Chapter 8: HQL ----

    @Test
    void getSingleResultOrNullReplacesTheTryCatch() {
        Book found = em.createQuery("select b from Book b where b.isbn = :isbn", Book.class)
                .setParameter("isbn", "ISBN-1000").getSingleResultOrNull();
        Book missing = em.createQuery("select b from Book b where b.isbn = :isbn", Book.class)
                .setParameter("isbn", "nope").getSingleResultOrNull();
        assertThat(found).isNotNull();
        assertThat(missing).isNull();
    }

    @Test
    @SuppressWarnings("unchecked")
    void windowFunctionRanksBooksPerAuthor() {
        List<Object[]> rows = em.createQuery("""
            select a.name, b.title,
                   rank() over (partition by a.id order by b.price desc) as price_rank
            from Book b join b.author a
            order by a.name, price_rank
            """).getResultList();
        assertThat(rows).hasSize(30);
        assertThat(rows.get(0)[2]).isEqualTo(1L);
    }

    @Test
    void commonTableExpressionInHql() {
        List<Tuple> rows = em.createQuery("""
            with expensive as (select b.author.id as authorId, count(b) as n from Book b where b.price > 13 group by b.author.id)
            select a.name as name, e.n as n from Author a join expensive e on e.authorId = a.id order by a.name
            """, Tuple.class).getResultList();
        assertThat(rows).hasSize(5);
        assertThat(rows.get(0).get("n", Long.class)).isEqualTo(3L);
    }

    @Test
    void nativeQueryWhenYouNeedPostgresFeatures() {
        Long n = ((Number) em.createNativeQuery("select count(*) from book where metadata is null or metadata = '{}'::jsonb")
                .getSingleResult()).longValue();
        assertThat(n).isEqualTo(30);
    }

    // ---- Chapter 9: projections ----

    @Test
    void interfaceProjectionSelectsOnlyTheColumnsItNeeds() {
        List<BookSummary> summaries = books.findSummaryByStatus(BookStatus.PUBLISHED);
        assertThat(summaries).hasSize(30);
        assertThat(summaries.get(0).getTitle()).startsWith("Book");
    }

    @Test
    void recordProjectionWithAJoinIsOneStatement() {
        long statements = queries.measure(() -> assertThat(books.findCards()).hasSize(30));
        assertThat(statements).isEqualTo(1);
    }

    @Test
    void aggregateDto() {
        List<AuthorStats> stats = books.authorStats();
        assertThat(stats).hasSize(5);
        assertThat(stats.get(0).books()).isEqualTo(6);
        assertThat(stats.get(0).averagePrice()).isEqualTo(13.5);
    }

    // ---- Chapter 10: Specifications and the metamodel ----

    static Specification<Book> priceBelow(BigDecimal max) {
        return (root, query, cb) -> cb.lessThan(root.get(Book_.price), max);
    }

    static Specification<Book> byAuthorCountry(String country) {
        return (root, query, cb) -> cb.equal(root.get(Book_.author).get(Author_.country), country);
    }

    @Test
    void specificationsComposeAndUseTheGeneratedMetamodel() {
        Specification<Book> spec = Specification.allOf(priceBelow(new BigDecimal("13")), byAuthorCountry("DE"));
        List<Book> result = books.findAll(spec);
        assertThat(result).hasSize(4);      // authors 2 and 4, books priced 11 and 12
    }
}
