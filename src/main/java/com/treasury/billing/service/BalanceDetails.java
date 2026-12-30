package com.treasury.billing.service;

import java.math.BigDecimal;
import java.time.YearMonth;

public record BalanceDetails(Long customerId, YearMonth month, BigDecimal averageBalance) {
}
