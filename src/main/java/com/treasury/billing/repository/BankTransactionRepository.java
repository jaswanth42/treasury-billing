package com.treasury.billing.repository;

import com.treasury.billing.domain.BankTransaction;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BankTransactionRepository extends JpaRepository<BankTransaction, Long> {

    @Query("""
            select t.paymentType, count(t)
            from BankTransaction t
            where t.customer.id = :customerId
              and t.transactionDate >= :fromInclusive
              and t.transactionDate < :toExclusive
            group by t.paymentType
            """)
    List<Object[]> countByType(Long customerId, LocalDate fromInclusive, LocalDate toExclusive);

    List<BankTransaction> findByCustomerIdOrderByTransactionDateDescIdDesc(Long customerId);
}
