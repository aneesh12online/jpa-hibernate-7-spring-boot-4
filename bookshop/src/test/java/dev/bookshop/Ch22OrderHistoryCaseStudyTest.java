package dev.bookshop;

import static org.assertj.core.api.Assertions.assertThat;

import dev.bookshop.domain.*;
import dev.bookshop.repo.*;
import dev.bookshop.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/** The "order history" screen: 40 orders, 3 lines each, 2 customers, 20 books. */
class Ch22OrderHistoryCaseStudyTest extends IntegrationTest {

    @Autowired OrderRepository orders;
    @Autowired BookRepository books;
    @Autowired CustomerRepository customers;
    @Autowired TransactionTemplate tx;

    @BeforeEach
    void data() {
        seed.catalogue(5, 4, 0);
        List<Customer> cs = customers.saveAll(List.of(
                new Customer("Ann", "ann@example.com", new Address("a", "b", "c")),
                new Customer("Ben", "ben@example.com", new Address("a", "b", "c"))));
        List<Book> bs = books.findAll();
        tx.executeWithoutResult(s -> {
            List<CustomerOrder> created = new ArrayList<>();
            for (int i = 0; i < 40; i++) {
                CustomerOrder order = new CustomerOrder(customers.getReferenceById(cs.get(i % 2).getId()));
                for (int l = 0; l < 3; l++) {
                    order.addLine(books.getReferenceById(bs.get((i + l) % 20).getId()), 1);
                }
                created.add(order);
            }
            orders.saveAll(created);
        });
    }

    @Test
    void firstVersionLoadsEntitiesAndWalksTheGraph() {
        long statements = queries.measure(() -> tx.executeWithoutResult(s -> {
            for (CustomerOrder o : orders.findAll()) {
                o.getCustomer().getName();
                o.getLines().forEach(line -> line.getBook().getTitle());
            }
        }));
        System.out.println("CASE STUDY naive=" + statements);
        assertThat(statements).isGreaterThan(40);
    }

    @Test
    void secondVersionFetchesTheGraphInOneStatement() {
        long statements = queries.measure(() -> tx.executeWithoutResult(s -> {
            for (CustomerOrder o : orders.findAllWithLines()) {
                o.getCustomer().getName();
                o.getLines().forEach(line -> line.getBook().getTitle());
            }
        }));
        assertThat(statements).isEqualTo(1);
    }

    @Test
    void thirdVersionReadsOnlyTheColumnsTheScreenShows() {
        long statements = queries.measure(() -> {
            List<OrderRow> rows = orders.findRows();
            assertThat(rows).hasSize(40);
            assertThat(rows.get(0).lines()).isEqualTo(3);
        });
        assertThat(statements).isEqualTo(1);
    }
}
