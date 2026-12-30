package com.treasury.billing.service;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Walks customers one at a time. The database work lives behind {@link Actions}
 * so this loop can be tested without a database.
 */
final class BillingLoop {

    private BillingLoop() {
    }

    interface Actions {
        WrittenInvoice bill(CustomerRef customer);

        Optional<InvoiceDetails> loadExisting(CustomerRef customer);

        void reportFailure(CustomerRef customer, RuntimeException error);
    }

    static BillingRunResult run(YearMonth month, List<CustomerRef> customers, Actions actions) {
        List<InvoiceDetails> created = new ArrayList<>();
        List<InvoiceDetails> existing = new ArrayList<>();
        List<BillingRunResult.Failure> failed = new ArrayList<>();
        for (CustomerRef customer : customers) {
            try {
                WrittenInvoice written = actions.bill(customer);
                if (written.created()) {
                    created.add(written.invoice());
                } else {
                    existing.add(written.invoice());
                }
            } catch (RuntimeException ex) {
                if (DuplicateInvoice.matches(ex)) {
                    Optional<InvoiceDetails> saved = actions.loadExisting(customer);
                    if (saved.isPresent()) {
                        existing.add(saved.get());
                        continue;
                    }
                }
                actions.reportFailure(customer, ex);
                failed.add(new BillingRunResult.Failure(
                        customer.id(),
                        customer.name(),
                        "Could not bill this customer"));
            }
        }
        return new BillingRunResult(month, List.copyOf(created), List.copyOf(existing), List.copyOf(failed));
    }
}
