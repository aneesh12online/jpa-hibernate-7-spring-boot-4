package dev.bookshop.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

@Entity
@SQLDelete(sql = "update review set deleted = true where id = ?")
@SQLRestriction("deleted = false")
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "review_gen")
    @SequenceGenerator(name = "review_gen", sequenceName = "review_seq", allocationSize = 50)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id")
    private Book book;

    @Column(nullable = false, length = 80)
    private String reviewer;

    private short rating;

    @Column(columnDefinition = "text")
    private String comment;

    private boolean deleted;

    protected Review() { }

    public Review(String reviewer, int rating, String comment) {
        this.reviewer = reviewer;
        this.rating = (short) rating;
        this.comment = comment;
    }

    public Long getId() { return id; }
    public Book getBook() { return book; }
    public String getReviewer() { return reviewer; }
    public int getRating() { return rating; }
    public String getComment() { return comment; }
    void setBook(Book book) { this.book = book; }
}
