package com.treasury.billing.service;

import com.treasury.billing.domain.Invoice;
import com.treasury.billing.error.NotFoundException;
import com.treasury.billing.repository.CustomerRepository;
import com.treasury.billing.repository.InvoiceRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvoiceQueryService {

    private final InvoiceRepository invoices;
    private final CustomerRepository customers;

    public InvoiceQueryService(InvoiceRepository invoices, CustomerRepository customers) {
        this.invoices = invoices;
        this.customers = customers;
    }

    @Transactional(readOnly = true)
    public InvoiceDetails get(Long id) {
        Invoice invoice = invoices.findById(id)
                .orElseThrow(() -> new NotFoundException("Invoice " + id + " was not found"));
        return InvoiceMapper.toDetails(invoice);
    }

    @Transactional(readOnly = true)
    public List<InvoiceDetails> listForCustomer(Long customerId) {
        if (!customers.existsById(customerId)) {
            throw new NotFoundException("Customer " + customerId + " was not found");
        }
        return invoices.findByCustomerIdOrderByMonthStartDesc(customerId).stream()
                .map(InvoiceMapper::toDetails)
                .toList();
    }
}
