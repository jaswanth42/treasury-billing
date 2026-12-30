package com.treasury.billing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(
        name = "average_balance",
        uniqueConstraints = @UniqueConstraint(name = "uk_balance_customer_month", columnNames = {"customer_id", "month_start"})
)
public class AverageBalance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Column(name = "month_start", nullable = false)
    private LocalDate monthStart;

    @Column(name = "average_balance", nullable = false, precision = 19, scale = 2)
    private BigDecimal averageBalance;

    protected AverageBalance() {
    }

    public AverageBalance(Customer customer, LocalDate monthStart, BigDecimal averageBalance) {
        this.customer = customer;
        this.monthStart = monthStart;
        this.averageBalance = averageBalance;
    }

    public Long getId() {
        return id;
    }

    public Customer getCustomer() {
        return customer;
    }

    public LocalDate getMonthStart() {
        return monthStart;
    }

    public BigDecimal getAverageBalance() {
        return averageBalance;
    }

    public void setAverageBalance(BigDecimal averageBalance) {
        this.averageBalance = averageBalance;
    }
}
