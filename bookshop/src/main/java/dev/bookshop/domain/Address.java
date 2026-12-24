package dev.bookshop.domain;

import jakarta.persistence.Embeddable;

@Embeddable
public record Address(String street, String city, String postalCode) { }
