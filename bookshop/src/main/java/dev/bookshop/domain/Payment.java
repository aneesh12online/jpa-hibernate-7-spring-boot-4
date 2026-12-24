package dev.bookshop.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "type", length = 20)
public abstract class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "payment_gen")
    @SequenceGenerator(name = "payment_gen", sequenceName = "payment_seq", allocationSize = 50)
    private Long id;

    @Column(nullable = false)
    private BigDecimal amount;

    protected Payment() { }

    protected Payment(BigDecimal amount) { this.amount = amount; }

    public Long getId() { return id; }
    public BigDecimal getAmount() { return amount; }
}
