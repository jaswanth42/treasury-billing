package com.treasury.billing.web;

import com.treasury.billing.service.InvoiceDetails;
import com.treasury.billing.service.InvoiceQueryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/invoices")
public class InvoiceController {

    private final InvoiceQueryService invoices;

    public InvoiceController(InvoiceQueryService invoices) {
        this.invoices = invoices;
    }

    @GetMapping("/{id}")
    public InvoiceDetails get(@PathVariable Long id) {
        return invoices.get(id);
    }
}
