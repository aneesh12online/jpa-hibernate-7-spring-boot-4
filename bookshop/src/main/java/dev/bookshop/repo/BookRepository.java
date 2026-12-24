package dev.bookshop.repo;

import dev.bookshop.domain.Book;
import dev.bookshop.domain.BookStatus;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.ScrollPosition;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Window;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookRepository extends JpaRepository<Book, Long>, JpaSpecificationExecutor<Book> {

    Optional<Book> findByIsbn(String isbn);

    List<Book> findByPublishedYearGreaterThanEqualOrderByTitleAsc(int year);

    List<Book> findByAuthorNameAndStatus(String authorName, BookStatus status);

    boolean existsByIsbn(String isbn);

    long countByStatus(BookStatus status);

    Page<Book> findByStatus(BookStatus status, Pageable pageable);

    Slice<Book> findSliceByStatus(BookStatus status, Pageable pageable);

    Window<Book> findFirst10ByStatusOrderByIdAsc(BookStatus status, ScrollPosition position);

    List<Book> findByStatusOrderByIdAsc(BookStatus status, Limit limit);

    @Query("select b from Book b where b.price between :min and :max order by b.price")
    List<Book> findInPriceRange(@Param("min") BigDecimal min, @Param("max") BigDecimal max);

    // ---- Chapter 12: the N+1 problem and its cures ----

    @Query("select b from Book b join fetch b.author")
    List<Book> findAllWithAuthor();

    @EntityGraph(attributePaths = "author")
    List<Book> findByStatus(BookStatus status);

    @EntityGraph(attributePaths = {"author", "categories"})
    @Query("select b from Book b")
    List<Book> findAllWithAuthorAndCategories();

    @Query("select b from Book b join fetch b.reviews where b.status = :status")
    List<Book> findWithReviews(@Param("status") BookStatus status);

    // ---- Chapter 9: projections ----

    List<BookSummary> findSummaryByStatus(BookStatus status);

    @Query("select new dev.bookshop.repo.BookCard(b.title, a.name, b.price) from Book b join b.author a order by b.id")
    List<BookCard> findCards();

    @Query("""
        select new dev.bookshop.repo.AuthorStats(a.name, count(b), avg(b.price))
        from Book b join b.author a
        group by a.name
        order by a.name
        """)
    List<AuthorStats> authorStats();

    // ---- Chapter 14: bulk update ----

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Book b set b.price = b.price * :factor where b.status = :status")
    int raisePrices(@Param("factor") BigDecimal factor, @Param("status") BookStatus status);

    // ---- Chapter 16: keyset pagination ----

    @Query("select b from Book b where b.id > :afterId order by b.id")
    List<Book> findNextPage(@Param("afterId") long afterId, Limit limit);

    Stream<Book> streamByStatus(BookStatus status);

    // ---- Chapter 12: paging together with a collection fetch ----

    @Query("select b.id from Book b where b.status = :status order by b.id")
    List<Long> findIdsByStatus(@Param("status") BookStatus status, Limit limit);

    @Query("select b from Book b left join fetch b.reviews where b.id in :ids order by b.id")
    List<Book> findWithReviewsByIds(@Param("ids") List<Long> ids);
}
