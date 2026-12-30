package com.treasury.billing.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;

public record InvoiceDetails(
        Long id,
        Long customerId,
        String customerName,
        YearMonth month,
        BigDecimal gross,
        BigDecimal credit,
        BigDecimal due,
        Instant createdAt,
        List<LineDetails> lines) {
}
