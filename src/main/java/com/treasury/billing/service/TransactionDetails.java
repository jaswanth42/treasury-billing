package com.treasury.billing.service;

import com.treasury.billing.domain.PaymentType;
import java.math.BigDecimal;
import java.time.LocalDate;

public record TransactionDetails(Long id, Long customerId, PaymentType type, BigDecimal amount, LocalDate date) {
}
