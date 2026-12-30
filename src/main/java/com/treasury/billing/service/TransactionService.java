package com.treasury.billing.service;

import com.treasury.billing.domain.BankTransaction;
import com.treasury.billing.domain.Customer;
import com.treasury.billing.domain.PaymentType;
import com.treasury.billing.error.BadRequestException;
import com.treasury.billing.error.ConflictException;
import com.treasury.billing.error.NotFoundException;
import com.treasury.billing.money.Amounts;
import com.treasury.billing.money.Months;
import com.treasury.billing.repository.BankTransactionRepository;
import com.treasury.billing.repository.CustomerRepository;
import com.treasury.billing.repository.InvoiceRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransactionService {

    private final CustomerRepository customers;
    private final BankTransactionRepository transactions;
    private final InvoiceRepository invoices;

    public TransactionService(
            CustomerRepository customers,
            BankTransactionRepository transactions,
            InvoiceRepository invoices) {
        this.customers = customers;
        this.transactions = transactions;
        this.invoices = invoices;
    }

    @Transactional
    public TransactionDetails record(Long customerId, PaymentType type, BigDecimal amount, LocalDate date) {
        if (type == null) {
            throw new BadRequestException("Type is required");
        }
        if (date == null) {
            throw new BadRequestException("Date is required");
        }
        BigDecimal scaled = Amounts.positiveMoney(amount, "Amount");
        // Lock the customer before the billed-month check so a billing run cannot
        // commit an invoice for this month while the payment is being saved.
        Customer customer = customers.lockById(customerId)
                .orElseThrow(() -> new NotFoundException("Customer " + customerId + " was not found"));
        YearMonth month = YearMonth.from(date);
        if (invoices.existsByCustomerIdAndMonthStart(customerId, Months.start(month))) {
            throw new ConflictException("Month " + month + " is already billed for this customer");
        }
        BankTransaction saved = transactions.save(new BankTransaction(customer, type, scaled, date));
        return new TransactionDetails(saved.getId(), customerId, type, saved.getAmount(), date);
    }

    @Transactional(readOnly = true)
    public List<TransactionDetails> list(Long customerId) {
        if (!customers.existsById(customerId)) {
            throw new NotFoundException("Customer " + customerId + " was not found");
        }
        return transactions.findByCustomerIdOrderByTransactionDateDescIdDesc(customerId).stream()
                .map(row -> new TransactionDetails(
                        row.getId(),
                        customerId,
                        row.getPaymentType(),
                        row.getAmount(),
                        row.getTransactionDate()))
                .toList();
    }
}
