package dev.bookshop.repo;

import java.math.BigDecimal;

public record OrderRow(Long orderId, String customerName, BigDecimal total, long lines) { }
