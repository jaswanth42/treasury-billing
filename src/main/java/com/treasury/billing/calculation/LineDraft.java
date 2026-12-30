package com.treasury.billing.calculation;

import java.math.BigDecimal;

public record LineDraft(int lineNumber, String description, int quantity, BigDecimal unitPrice, BigDecimal total) {
}
