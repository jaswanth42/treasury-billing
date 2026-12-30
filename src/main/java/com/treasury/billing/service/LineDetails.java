package com.treasury.billing.service;

import java.math.BigDecimal;

public record LineDetails(String description, int quantity, BigDecimal unitPrice, BigDecimal total) {
}
