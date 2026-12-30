package com.treasury.billing.domain;

public enum FeeType {
    WIRE("Wire transfers"),
    CHEQUE("Cheques"),
    ACH("ACH payments"),
    MONTHLY("Monthly account fee");

    private final String description;

    FeeType(String description) {
        this.description = description;
    }

    public String description() {
        return description;
    }

    public static FeeType from(PaymentType type) {
        return FeeType.valueOf(type.name());
    }
}
