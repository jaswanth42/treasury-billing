package com.treasury.billing.service;

import com.treasury.billing.domain.AverageBalance;
import com.treasury.billing.domain.Customer;
import com.treasury.billing.error.ConflictException;
import com.treasury.billing.error.NotFoundException;
import com.treasury.billing.money.Amounts;
import com.treasury.billing.money.Months;
import com.treasury.billing.repository.AverageBalanceRepository;
import com.treasury.billing.repository.CustomerRepository;
import com.treasury.billing.repository.InvoiceRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BalanceService {

    private final CustomerRepository customers;
    private final AverageBalanceRepository balances;
    private final InvoiceRepository invoices;

    public BalanceService(
            CustomerRepository customers,
            AverageBalanceRepository balances,
            InvoiceRepository invoices) {
        this.customers = customers;
        this.balances = balances;
        this.invoices = invoices;
    }

    @Transactional
    public BalanceDetails set(Long customerId, YearMonth month, BigDecimal averageBalance) {
        BigDecimal scaled = Amounts.nonNegativeMoney(averageBalance, "Average balance");
        Customer customer = customers.lockById(customerId)
                .orElseThrow(() -> new NotFoundException("Customer " + customerId + " was not found"));
        LocalDate monthStart = Months.start(month);
        if (invoices.existsByCustomerIdAndMonthStart(customerId, monthStart)) {
            throw new ConflictException("Month " + month + " is already billed for this customer");
        }
        AverageBalance balance = balances.findByCustomerIdAndMonthStart(customerId, monthStart)
                .orElseGet(() -> new AverageBalance(customer, monthStart, scaled));
        balance.setAverageBalance(scaled);
        balances.save(balance);
        return new BalanceDetails(customerId, month, scaled);
    }

    @Transactional(readOnly = true)
    public BalanceDetails get(Long customerId, YearMonth month) {
        if (!customers.existsById(customerId)) {
            throw new NotFoundException("Customer " + customerId + " was not found");
        }
        return balances.findByCustomerIdAndMonthStart(customerId, Months.start(month))
                .map(row -> new BalanceDetails(customerId, month, row.getAverageBalance()))
                .orElseThrow(() -> new NotFoundException("No average balance is recorded for " + month));
    }
}
