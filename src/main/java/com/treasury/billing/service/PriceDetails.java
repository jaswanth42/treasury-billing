package com.treasury.billing.service;

import com.treasury.billing.domain.FeeType;
import java.math.BigDecimal;
import java.time.LocalDate;

public record PriceDetails(Long id, FeeType type, BigDecimal amount, LocalDate effectiveFrom) {
}
