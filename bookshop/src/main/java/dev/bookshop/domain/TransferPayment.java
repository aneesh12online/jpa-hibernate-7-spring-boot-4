package dev.bookshop.domain;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.math.BigDecimal;

@Entity
@DiscriminatorValue("TRANSFER")
public class TransferPayment extends Payment {

    @Column(length = 34)
    private String iban;

    protected TransferPayment() { }

    public TransferPayment(BigDecimal amount, String iban) {
        super(amount);
        this.iban = iban;
    }

    public String getIban() { return iban; }
}
