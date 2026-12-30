package com.treasury.billing.service;

import com.treasury.billing.calculation.BillingCalculator;
import com.treasury.billing.calculation.InvoiceDraft;
import com.treasury.billing.calculation.LineDraft;
import com.treasury.billing.domain.Customer;
import com.treasury.billing.domain.FeeType;
import com.treasury.billing.domain.Invoice;
import com.treasury.billing.domain.PaymentType;
import com.treasury.billing.error.NotFoundException;
import com.treasury.billing.money.Amounts;
import com.treasury.billing.money.Months;
import com.treasury.billing.repository.AverageBalanceRepository;
import com.treasury.billing.repository.BankTransactionRepository;
import com.treasury.billing.repository.CustomerRepository;
import com.treasury.billing.repository.InvoiceRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerInvoiceWriter {

    private final CustomerRepository customers;
    private final BankTransactionRepository transactions;
    private final AverageBalanceRepository balances;
    private final InvoiceRepository invoices;

    public CustomerInvoiceWriter(
            CustomerRepository customers,
            BankTransactionRepository transactions,
            AverageBalanceRepository balances,
            InvoiceRepository invoices) {
        this.customers = customers;
        this.transactions = transactions;
        this.balances = balances;
        this.invoices = invoices;
    }

    /**
     * Bills one customer in its own database transaction.
     * The customer row stays locked until the invoice is saved, so a payment
     * for this month cannot land in the middle of the calculation.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public WrittenInvoice bill(
            Long customerId,
            YearMonth month,
            Map<FeeType, BigDecimal> unitPrices,
            BigDecimal annualRate) {
        Customer customer = customers.lockById(customerId)
                .orElseThrow(() -> new NotFoundException("Customer " + customerId + " was not found"));
        LocalDate monthStart = Months.start(month);
        Optional<Invoice> existing = invoices.findByCustomerIdAndMonthStart(customerId, monthStart);
        if (existing.isPresent()) {
            return new WrittenInvoice(InvoiceMapper.toDetails(existing.get()), false);
        }

        Map<PaymentType, Integer> counts = countsFor(customerId, monthStart, monthStart.plusMonths(1));
        BigDecimal averageBalance = balances.findByCustomerIdAndMonthStart(customerId, monthStart)
                .map(row -> row.getAverageBalance())
                .orElse(Amounts.ZERO);
        InvoiceDraft draft = BillingCalculator.calculate(counts, unitPrices, averageBalance, annualRate);

        Invoice invoice = new Invoice(
                customer,
                monthStart,
                draft.gross(),
                draft.credit(),
                draft.due(),
                // timestamp(6) stores microseconds, so a nanosecond value would not match on the next read.
                Instant.now().truncatedTo(ChronoUnit.MICROS));
        for (LineDraft line : draft.lines()) {
            invoice.addLine(line.lineNumber(), line.description(), line.quantity(), line.unitPrice(), line.total());
        }
        invoices.saveAndFlush(invoice);
        return new WrittenInvoice(InvoiceMapper.toDetails(invoice), true);
    }

    @Transactional(readOnly = true)
    public Optional<InvoiceDetails> load(Long customerId, YearMonth month) {
        return invoices.findByCustomerIdAndMonthStart(customerId, Months.start(month)).map(InvoiceMapper::toDetails);
    }

    private Map<PaymentType, Integer> countsFor(Long customerId, LocalDate fromInclusive, LocalDate toExclusive) {
        Map<PaymentType, Integer> counts = new EnumMap<>(PaymentType.class);
        for (Object[] row : transactions.countByType(customerId, fromInclusive, toExclusive)) {
            counts.put((PaymentType) row[0], ((Number) row[1]).intValue());
        }
        return counts;
    }
}
