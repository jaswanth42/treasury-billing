package com.treasury.billing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "credit_rate")
public class CreditRate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "annual_rate", nullable = false, precision = 12, scale = 8)
    private BigDecimal annualRate;

    @Column(name = "effective_from", nullable = false, unique = true)
    private LocalDate effectiveFrom;

    protected CreditRate() {
    }

    public CreditRate(BigDecimal annualRate, LocalDate effectiveFrom) {
        this.annualRate = annualRate;
        this.effectiveFrom = effectiveFrom;
    }

    public Long getId() {
        return id;
    }

    public BigDecimal getAnnualRate() {
        return annualRate;
    }

    public LocalDate getEffectiveFrom() {
        return effectiveFrom;
    }
}
