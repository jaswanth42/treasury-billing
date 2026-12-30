package com.treasury.billing.service;

import com.treasury.billing.domain.Invoice;
import com.treasury.billing.domain.InvoiceLine;
import java.time.YearMonth;
import java.util.List;

final class InvoiceMapper {

    private InvoiceMapper() {
    }

    static InvoiceDetails toDetails(Invoice invoice) {
        List<LineDetails> lines = invoice.getLines().stream()
                .map(InvoiceMapper::toLine)
                .toList();
        return new InvoiceDetails(
                invoice.getId(),
                invoice.getCustomer().getId(),
                invoice.getCustomer().getName(),
                YearMonth.from(invoice.getMonthStart()),
                invoice.getGrossAmount(),
                invoice.getCreditAmount(),
                invoice.getAmountDue(),
                invoice.getCreatedAt(),
                lines);
    }

    private static LineDetails toLine(InvoiceLine line) {
        return new LineDetails(line.getDescription(), line.getQuantity(), line.getUnitPrice(), line.getLineTotal());
    }
}
