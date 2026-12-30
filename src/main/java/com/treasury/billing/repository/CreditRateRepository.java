package com.treasury.billing.repository;

import com.treasury.billing.domain.CreditRate;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CreditRateRepository extends JpaRepository<CreditRate, Long> {

    Optional<CreditRate> findFirstByEffectiveFromLessThanEqualOrderByEffectiveFromDesc(LocalDate day);

    boolean existsByEffectiveFrom(LocalDate effectiveFrom);
}
