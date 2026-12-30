package com.treasury.billing.service;

import com.treasury.billing.domain.Customer;
import com.treasury.billing.domain.FeeType;
import com.treasury.billing.repository.CustomerRepository;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

@Service
public class BillingRunService {

    private static final Logger log = LoggerFactory.getLogger(BillingRunService.class);

    private final CustomerRepository customers;
    private final PricingService pricing;
    private final CustomerInvoiceWriter writer;

    public BillingRunService(CustomerRepository customers, PricingService pricing, CustomerInvoiceWriter writer) {
        this.customers = customers;
        this.pricing = pricing;
        this.writer = writer;
    }

    public BillingRunResult billMonth(YearMonth month) {
        Map<FeeType, BigDecimal> prices = pricing.pricesInEffect(month.atDay(1));
        BigDecimal annualRate = pricing.creditRateInEffect(month.atDay(1));
        List<CustomerRef> refs = customers.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
                .map(BillingRunService::ref)
                .toList();
        log.info("Billing {} customer(s) for {}", refs.size(), month);
        BillingRunResult result = BillingLoop.run(month, refs, new BillingLoop.Actions() {
            @Override
            public WrittenInvoice bill(CustomerRef customer) {
                return writer.bill(customer.id(), month, prices, annualRate);
            }

            @Override
            public Optional<InvoiceDetails> loadExisting(CustomerRef customer) {
                return writer.load(customer.id(), month);
            }

            @Override
            public void reportFailure(CustomerRef customer, RuntimeException error) {
                log.error("Could not bill customer {} for {}", customer.id(), month, error);
            }
        });
        log.info("Billing {} finished with {} created, {} already existing and {} failed",
                month, result.created().size(), result.existing().size(), result.failed().size());
        return result;
    }

    private static CustomerRef ref(Customer customer) {
        return new CustomerRef(customer.getId(), customer.getName());
    }
}
