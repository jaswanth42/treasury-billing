package com.treasury.billing.service;

/**
 * One customer's invoice from a billing run, and whether this call created it.
 */
public record WrittenInvoice(InvoiceDetails invoice, boolean created) {
}
