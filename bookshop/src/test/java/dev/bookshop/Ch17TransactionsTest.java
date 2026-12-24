package dev.bookshop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.bookshop.domain.*;
import dev.bookshop.repo.*;
import dev.bookshop.service.OrderService;
import dev.bookshop.support.IntegrationTest;
import java.io.IOException;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class Ch17TransactionsTest extends IntegrationTest {

    @Autowired OrderService orderService;
    @Autowired BookRepository books;
    @Autowired CustomerRepository customers;
    @Autowired StockRepository stocks;

    Long customerId;
    Long bookId;

    @BeforeEach
    void data() {
        seed.catalogue(1, 1, 0);
        bookId = books.findAll().get(0).getId();
        stocks.save(new Stock(bookId, 10));
        customerId = customers.save(new Customer("Zoe", "zoe@example.com", new Address("A", "B", "C"))).getId();
    }

    private long orders() { return jdbc.queryForObject("select count(*) from orders", Long.class); }
    private long notes() { return jdbc.queryForObject("select count(*) from audit_note", Long.class); }
    private int stock() { return jdbc.queryForObject("select quantity from stock", Integer.class); }

    @Test
    void successfulOrderCommitsOrderLineAndStockTogether() {
        orderService.placeOrder(customerId, bookId, 3);
        assertThat(orders()).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from order_line", Long.class)).isEqualTo(1);
        assertThat(stock()).isEqualTo(7);
    }

    @Test
    void runtimeExceptionRollsEverythingBack() {
        assertThatThrownBy(() -> orderService.placeOrder(customerId, bookId, 99))
                .isInstanceOf(IllegalStateException.class);
        assertThat(orders()).isZero();
        assertThat(stock()).isEqualTo(10);
    }

    @Test
    void requiresNewSurvivesTheCallersRollback() {
        assertThatThrownBy(() -> orderService.placeOrderThatFails(customerId, bookId, 1))
                .hasMessage("payment declined");
        assertThat(orders()).isZero();
        assertThat(stock()).isEqualTo(10);
        assertThat(jdbc.queryForList("select message from audit_note", String.class))
                .containsExactly("attempt to order book " + bookId);   // the joined note rolled back
    }

    @Test
    void checkedExceptionCommitsUnlessYouAskOtherwise() {
        assertThatThrownBy(() -> orderService.placeOrderThenFailWithCheckedException(customerId, bookId))
                .isInstanceOf(IOException.class);
        assertThat(orders()).isEqualTo(1);                   // committed despite the exception

        assertThatThrownBy(() -> orderService.placeOrderThenFailWithCheckedExceptionRolledBack(customerId, bookId))
                .isInstanceOf(IOException.class);
        assertThat(orders()).isEqualTo(1);                   // still 1: the second one rolled back
    }

    @Test
    void selfInvocationIgnoresRequiresNew() {
        assertThatThrownBy(() -> orderService.selfInvocationPitfall()).isInstanceOf(IllegalStateException.class);
        assertThat(notes()).isZero();                         // the "separate" transaction was never started
    }

    @Test
    void readOnlyTransactionDoesNotFlushChanges() {
        BigDecimal before = jdbc.queryForObject("select price from book", BigDecimal.class);
        orderService.tryToChangePriceInReadOnlyTransaction(bookId);
        assertThat(jdbc.queryForObject("select price from book", BigDecimal.class)).isEqualByComparingTo(before);
    }
}
