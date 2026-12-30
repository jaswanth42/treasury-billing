package com.treasury.billing.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class BillingLoopTest {

    private final YearMonth month = YearMonth.of(2026, 1);

    @Test
    void aFailureForOneCustomerDoesNotStopTheOthers() {
        CustomerRef broken = new CustomerRef(1L, "Broken");
        CustomerRef healthy = new CustomerRef(2L, "Healthy");
        InvoiceDetails saved = invoice(20L, healthy);
        AtomicInteger reports = new AtomicInteger();

        BillingRunResult result = BillingLoop.run(month, List.of(broken, healthy), new BillingLoop.Actions() {
            @Override
            public WrittenInvoice bill(CustomerRef customer) {
                if (customer.id().equals(broken.id())) {
                    throw new IllegalStateException("boom");
                }
                return new WrittenInvoice(saved, true);
            }

            @Override
            public Optional<InvoiceDetails> loadExisting(CustomerRef customer) {
                return Optional.empty();
            }

            @Override
            public void reportFailure(CustomerRef customer, RuntimeException error) {
                reports.incrementAndGet();
            }
        });

        assertThat(result.failed()).extracting(BillingRunResult.Failure::customerId).containsExactly(1L);
        assertThat(result.created()).containsExactly(saved);
        assertThat(result.existing()).isEmpty();
        assertThat(reports).hasValue(1);
    }

    @Test
    void anInvoiceThatAlreadyExistsIsNotReportedAsCreated() {
        CustomerRef customer = new CustomerRef(3L, "Again");
        InvoiceDetails saved = invoice(8L, customer);

        BillingRunResult result = BillingLoop.run(month, List.of(customer), new BillingLoop.Actions() {
            @Override
            public WrittenInvoice bill(CustomerRef ignored) {
                return new WrittenInvoice(saved, false);
            }

            @Override
            public Optional<InvoiceDetails> loadExisting(CustomerRef ignored) {
                return Optional.empty();
            }

            @Override
            public void reportFailure(CustomerRef ignored, RuntimeException error) {
                throw new AssertionError(error);
            }
        });

        assertThat(result.created()).isEmpty();
        assertThat(result.existing()).containsExactly(saved);
        assertThat(result.failed()).isEmpty();
    }

    @Test
    void aDuplicateInsertReturnsTheInvoiceThatWasSaved() {
        CustomerRef customer = new CustomerRef(5L, "Race");
        InvoiceDetails saved = invoice(9L, customer);

        BillingRunResult result = BillingLoop.run(month, List.of(customer), new BillingLoop.Actions() {
            @Override
            public WrittenInvoice bill(CustomerRef ignored) {
                throw new DataIntegrityViolationException("uk_invoice_customer_month");
            }

            @Override
            public Optional<InvoiceDetails> loadExisting(CustomerRef ignored) {
                return Optional.of(saved);
            }

            @Override
            public void reportFailure(CustomerRef ignored, RuntimeException error) {
                throw new AssertionError("duplicate invoice should be returned, not failed");
            }
        });

        assertThat(result.failed()).isEmpty();
        assertThat(result.created()).isEmpty();
        assertThat(result.existing()).containsExactly(saved);
    }

    private static InvoiceDetails invoice(long id, CustomerRef customer) {
        return new InvoiceDetails(
                id,
                customer.id(),
                customer.name(),
                YearMonth.of(2026, 1),
                new BigDecimal("500.00"),
                new BigDecimal("0.00"),
                new BigDecimal("500.00"),
                Instant.parse("2026-02-01T00:00:00Z"),
                List.of());
    }
}
