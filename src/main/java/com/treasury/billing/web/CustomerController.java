package com.treasury.billing.web;

import com.treasury.billing.domain.PaymentType;
import com.treasury.billing.money.Months;
import com.treasury.billing.service.BalanceDetails;
import com.treasury.billing.service.BalanceService;
import com.treasury.billing.service.CustomerDetails;
import com.treasury.billing.service.CustomerService;
import com.treasury.billing.service.InvoiceDetails;
import com.treasury.billing.service.InvoiceQueryService;
import com.treasury.billing.service.TransactionDetails;
import com.treasury.billing.service.TransactionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/customers")
public class CustomerController {

    private final CustomerService customers;
    private final TransactionService transactions;
    private final BalanceService balances;
    private final InvoiceQueryService invoices;

    public CustomerController(
            CustomerService customers,
            TransactionService transactions,
            BalanceService balances,
            InvoiceQueryService invoices) {
        this.customers = customers;
        this.transactions = transactions;
        this.balances = balances;
        this.invoices = invoices;
    }

    @PostMapping
    public ResponseEntity<CustomerDetails> create(@Valid @RequestBody CreateCustomerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(customers.create(request.name()));
    }

    @GetMapping
    public List<CustomerDetails> list(@RequestParam(required = false) String name) {
        return customers.list(name);
    }

    @GetMapping("/{id}")
    public CustomerDetails get(@PathVariable Long id) {
        return customers.get(id);
    }

    @PostMapping("/{id}/transactions")
    public ResponseEntity<TransactionDetails> recordTransaction(
            @PathVariable Long id,
            @Valid @RequestBody RecordTransactionRequest request) {
        TransactionDetails saved = transactions.record(id, request.type(), request.amount(), request.date());
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @GetMapping("/{id}/transactions")
    public List<TransactionDetails> listTransactions(@PathVariable Long id) {
        return transactions.list(id);
    }

    @GetMapping("/{id}/balances/{month}")
    public BalanceDetails getBalance(@PathVariable Long id, @PathVariable String month) {
        return balances.get(id, Months.parse(month));
    }

    @PutMapping("/{id}/balances/{month}")
    public BalanceDetails setBalance(
            @PathVariable Long id,
            @PathVariable String month,
            @Valid @RequestBody SetBalanceRequest request) {
        return balances.set(id, Months.parse(month), request.averageBalance());
    }

    @GetMapping("/{id}/invoices")
    public List<InvoiceDetails> listInvoices(@PathVariable Long id) {
        return invoices.listForCustomer(id);
    }

    public record CreateCustomerRequest(@NotBlank @Size(max = 200) String name) {
    }

    public record RecordTransactionRequest(
            @NotNull PaymentType type,
            @NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal amount,
            @NotNull LocalDate date) {
    }

    public record SetBalanceRequest(
            @NotNull @PositiveOrZero @Digits(integer = 17, fraction = 2) BigDecimal averageBalance) {
    }
}
