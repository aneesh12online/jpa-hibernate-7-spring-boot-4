package dev.bookshop.domain;

import jakarta.persistence.*;

/** Deliberately mapped with IDENTITY, to measure what that costs for inserts (Chapter 14). */
@Entity
@Table(name = "audit_note")
public class AuditNote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String message;

    protected AuditNote() { }

    public AuditNote(String message) { this.message = message; }

    public Long getId() { return id; }
    public String getMessage() { return message; }
}
