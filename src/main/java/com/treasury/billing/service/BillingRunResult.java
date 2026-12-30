package com.treasury.billing.service;

import java.time.YearMonth;
import java.util.List;

public record BillingRunResult(
        YearMonth month,
        List<InvoiceDetails> created,
        List<InvoiceDetails> existing,
        List<Failure> failed) {

    public record Failure(Long customerId, String customerName, String message) {
    }
}
