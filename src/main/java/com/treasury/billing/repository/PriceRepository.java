package com.treasury.billing.repository;

import com.treasury.billing.domain.FeeType;
import com.treasury.billing.domain.Price;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PriceRepository extends JpaRepository<Price, Long> {

    List<Price> findByEffectiveFromLessThanEqualOrderByEffectiveFromDesc(LocalDate day);

    boolean existsByFeeTypeAndEffectiveFrom(FeeType feeType, LocalDate effectiveFrom);
}
