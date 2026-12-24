package dev.bookshop.repo;

import java.math.BigDecimal;

public record BookCard(String title, String authorName, BigDecimal price) { }
