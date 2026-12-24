package dev.bookshop.service;

import dev.bookshop.domain.*;
import dev.bookshop.repo.*;
import java.io.IOException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private final BookRepository books;
    private final CustomerRepository customers;
    private final OrderRepository orders;
    private final StockRepository stocks;
    private final AuditService audit;

    public OrderService(BookRepository books, CustomerRepository customers, OrderRepository orders,
                        StockRepository stocks, AuditService audit) {
        this.books = books;
        this.customers = customers;
        this.orders = orders;
        this.stocks = stocks;
        this.audit = audit;
    }

    @Transactional
    public Long placeOrder(Long customerId, Long bookId, int quantity) {
        Book book = books.findById(bookId).orElseThrow();
        stocks.findById(bookId).orElseThrow().remove(quantity);       // dirty checking writes it
        CustomerOrder order = new CustomerOrder(customers.getReferenceById(customerId));
        order.addLine(book, quantity);
        return orders.save(order).getId();
    }

    /** The audit note is written in its own transaction, then the order fails. */
    @Transactional
    public void placeOrderThatFails(Long customerId, Long bookId, int quantity) {
        audit.recordInNewTransaction("attempt to order book " + bookId);
        audit.recordInSameTransaction("joined note for book " + bookId);
        placeOrder(customerId, bookId, quantity);
        throw new IllegalStateException("payment declined");
    }

    /** A checked exception does NOT roll back by default. */
    @Transactional
    public void placeOrderThenFailWithCheckedException(Long customerId, Long bookId) throws IOException {
        placeOrder(customerId, bookId, 1);
        throw new IOException("label printer offline");
    }

    @Transactional(rollbackFor = IOException.class)
    public void placeOrderThenFailWithCheckedExceptionRolledBack(Long customerId, Long bookId) throws IOException {
        placeOrder(customerId, bookId, 1);
        throw new IOException("label printer offline");
    }

    /** Self-invocation: this.audit() bypasses the Spring proxy, so REQUIRES_NEW is ignored. */
    @Transactional
    public void selfInvocationPitfall() {
        auditViaThis("written through this");
        throw new IllegalStateException("boom");
    }

    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void auditViaThis(String message) {
        audit.recordInSameTransaction(message);
    }

    @Transactional(readOnly = true)
    public void tryToChangePriceInReadOnlyTransaction(Long bookId) {
        books.findById(bookId).orElseThrow().setPrice(new java.math.BigDecimal("1.00"));
    }
}
