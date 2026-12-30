package com.treasury.billing.repository;

import com.treasury.billing.domain.Invoice;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    boolean existsByCustomerIdAndMonthStart(Long customerId, LocalDate monthStart);

    Optional<Invoice> findByCustomerIdAndMonthStart(Long customerId, LocalDate monthStart);

    List<Invoice> findByCustomerIdOrderByMonthStartDesc(Long customerId);
}
