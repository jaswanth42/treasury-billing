package com.treasury.billing.service;

import org.springframework.dao.DataIntegrityViolationException;

final class DuplicateInvoice {

    private DuplicateInvoice() {
    }

    static boolean matches(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof DataIntegrityViolationException) {
                return true;
            }
            String message = current.getMessage();
            if (message != null && message.contains("uk_invoice_customer_month")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
