package dev.bookshop;

import static org.assertj.core.api.Assertions.assertThat;

import dev.bookshop.domain.*;
import dev.bookshop.repo.*;
import dev.bookshop.support.IntegrationTest;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

class Ch04to06MappingTest extends IntegrationTest {

    @Autowired AuthorRepository authors;
    @Autowired BookRepository books;
    @Autowired CustomerRepository customers;
    @Autowired PaymentRepository payments;
    @Autowired EntityManager em;
    @Autowired TransactionTemplate tx;

    private Long createBook() {
        return tx.execute(s -> {
            Author author = authors.save(new Author("Ada", "UK"));
            Book book = new Book("Mapping", "ISBN-1", new BigDecimal("29.90"), 2026);
            book.getMetadata().put("format", "paperback");
            book.getMetadata().put("pages", "240");
            author.addBook(book);
            return books.save(book).getId();
        });
    }

    @Test
    void enumIsStoredAsText() {
        createBook();
        String status = jdbc.queryForObject("select status from book", String.class);
        assertThat(status).isEqualTo("DRAFT");
    }

    @Test
    void jsonColumnRoundTrips() {
        Long id = createBook();
        String json = jdbc.queryForObject("select metadata::text from book", String.class);
        assertThat(json).contains("\"format\"").contains("paperback");
        Book loaded = tx.execute(s -> books.findById(id).orElseThrow());
        assertThat(loaded.getMetadata()).containsEntry("pages", "240");
    }

    @Test
    void auditingFillsTimestamps() {
        Long id = createBook();
        Book book = tx.execute(s -> books.findById(id).orElseThrow());
        assertThat(book.getCreatedAt()).isNotNull();
        assertThat(book.getUpdatedAt()).isNotNull();
    }

    @Test
    void versionIncrementsOnEveryUpdate() {
        Long id = createBook();
        tx.executeWithoutResult(s -> books.findById(id).orElseThrow().setPrice(new BigDecimal("19.90")));
        tx.executeWithoutResult(s -> books.findById(id).orElseThrow().setPrice(new BigDecimal("9.90")));
        long version = tx.execute(s -> books.findById(id).orElseThrow().getVersion());
        assertThat(version).isEqualTo(2);
    }

    @Test
    void embeddableIsFlattenedIntoTheOwnerTable() {
        customers.save(new Customer("Alan", "alan@example.com", new Address("Main St 1", "Berlin", "10115")));
        assertThat(jdbc.queryForObject("select city from customer", String.class)).isEqualTo("Berlin");
        Customer loaded = customers.findAll().get(0);
        assertThat(loaded.getAddress().postalCode()).isEqualTo("10115");
    }

    @Test
    void attributeConverterNormalisesEmailBeforeItIsWritten() {
        customers.save(new Customer("Mia", "Mia.Smith@Example.COM", new Address("S", "C", "1")));
        assertThat(jdbc.queryForObject("select email from customer", String.class)).isEqualTo("mia.smith@example.com");
    }

    @Test
    void softDeleteHidesReviews() {
        Long id = createBook();
        tx.executeWithoutResult(s -> {
            Book book = books.findById(id).orElseThrow();
            book.addReview(new Review("amy", 5, "great"));
            book.addReview(new Review("bob", 2, "meh"));
        });
        tx.executeWithoutResult(s -> {
            Book book = books.findById(id).orElseThrow();
            book.removeReview(book.getReviews().get(0));     // orphanRemoval issues the @SQLDelete
        });
        assertThat(jdbc.queryForObject("select count(*) from review", Long.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from review where deleted", Long.class)).isEqualTo(1);
        int visible = tx.execute(s -> books.findById(id).orElseThrow().getReviews().size());
        assertThat(visible).isEqualTo(1);
    }

    @Test
    void singleTableInheritanceUsesADiscriminator() {
        payments.save(new CardPayment(new BigDecimal("10.00"), "4242"));
        payments.save(new TransferPayment(new BigDecimal("20.00"), "DE89370400440532013000"));
        List<String> types = jdbc.queryForList("select type from payment order by type", String.class);
        assertThat(types).containsExactly("CARD", "TRANSFER");
        assertThat(payments.findAll()).hasSize(2)
                .anyMatch(p -> p instanceof CardPayment)
                .anyMatch(p -> p instanceof TransferPayment);
    }

    @Test
    void equalsOnBusinessKeyKeepsSetsStable() {
        Book a = new Book("A", "ISBN-X", BigDecimal.ONE, 2020);
        Book b = new Book("B", "ISBN-X", BigDecimal.TEN, 2021);
        assertThat(a).isEqualTo(b).hasSameHashCodeAs(b);
    }
}
