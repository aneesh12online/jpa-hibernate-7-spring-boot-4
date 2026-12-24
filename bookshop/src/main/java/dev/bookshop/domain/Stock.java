package dev.bookshop.domain;

import jakarta.persistence.*;

@Entity
public class Stock {

    @Id
    @Column(name = "book_id")
    private Long bookId;

    private int quantity;

    @Version
    private long version;

    protected Stock() { }

    public Stock(Long bookId, int quantity) {
        this.bookId = bookId;
        this.quantity = quantity;
    }

    public Long getBookId() { return bookId; }
    public int getQuantity() { return quantity; }
    public long getVersion() { return version; }

    public void remove(int amount) {
        if (amount > quantity) {
            throw new IllegalStateException("Not enough stock for book " + bookId);
        }
        quantity -= amount;
    }
}
