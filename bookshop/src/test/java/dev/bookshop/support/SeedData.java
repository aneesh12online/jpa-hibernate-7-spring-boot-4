package dev.bookshop.support;

import dev.bookshop.domain.*;
import dev.bookshop.repo.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Creates a predictable catalogue: authors x booksPerAuthor books, each with a few reviews and categories. */
@Component
public class SeedData {

    private final AuthorRepository authors;
    private final CategoryRepository categories;
    private final TransactionTemplate tx;

    public SeedData(AuthorRepository authors, CategoryRepository categories, TransactionTemplate tx) {
        this.authors = authors;
        this.categories = categories;
        this.tx = tx;
    }

    public void catalogue(int authorCount, int booksPerAuthor, int reviewsPerBook) {
        tx.executeWithoutResult(status -> {
            List<Category> cats = categories.saveAll(List.of(
                    new Category("Java"), new Category("Databases"), new Category("Architecture")));
            List<Author> created = new ArrayList<>();
            int isbn = 1000;
            for (int a = 1; a <= authorCount; a++) {
                Author author = new Author("Author " + a, a % 2 == 0 ? "DE" : "US");
                for (int b = 1; b <= booksPerAuthor; b++) {
                    Book book = new Book("Book " + a + "-" + b, "ISBN-" + (isbn++),
                            BigDecimal.valueOf(10 + b), 2015 + (b % 10));
                    book.setStatus(BookStatus.PUBLISHED);
                    book.getCategories().add(cats.get((a + b) % cats.size()));
                    for (int r = 1; r <= reviewsPerBook; r++) {
                        book.addReview(new Review("reader" + r, 1 + (r % 5), "Review " + r));
                    }
                    author.addBook(book);
                }
                created.add(author);
            }
            authors.saveAll(created);
        });
    }
}
