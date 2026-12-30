package com.treasury.billing.repository;

import com.treasury.billing.domain.AverageBalance;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AverageBalanceRepository extends JpaRepository<AverageBalance, Long> {

    Optional<AverageBalance> findByCustomerIdAndMonthStart(Long customerId, LocalDate monthStart);
}
