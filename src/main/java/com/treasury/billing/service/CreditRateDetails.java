package com.treasury.billing.service;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreditRateDetails(Long id, BigDecimal annualRate, LocalDate effectiveFrom) {
}
