package com.treasury.billing;

import static org.assertj.core.api.Assertions.assertThat;

import com.treasury.billing.service.BillingRunResult;
import com.treasury.billing.service.BillingRunService;
import java.sql.Date;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@Tag("performance")
@SpringBootTest
class BillingPerformanceTest extends PostgresTest {

    private static final int CUSTOMERS = 1_000;
    private static final int TRANSACTIONS_PER_CUSTOMER = 100;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private BillingRunService billingRunService;

    @Test
    @Timeout(value = 5, unit = TimeUnit.MINUTES)
    void billsThousandCustomersWithinOneMinute() {
        jdbc.update("insert into price(fee_type, amount, effective_from) values ('WIRE', 25.00, '2026-06-01')");
        jdbc.update("insert into price(fee_type, amount, effective_from) values ('CHEQUE', 5.00, '2026-06-01')");
        jdbc.update("insert into price(fee_type, amount, effective_from) values ('ACH', 1.00, '2026-06-01')");
        jdbc.update("insert into price(fee_type, amount, effective_from) values ('MONTHLY', 500.00, '2026-06-01')");
        jdbc.update("insert into credit_rate(annual_rate, effective_from) values (0.03, '2026-06-01')");

        jdbc.batchUpdate("insert into customer(name) values (?)", names());
        List<Long> customerIds = jdbc.queryForList("select id from customer order by id", Long.class);
        assertThat(customerIds).hasSize(CUSTOMERS);
        insertTransactions(customerIds);

        long started = System.nanoTime();
        BillingRunResult result = billingRunService.billMonth(YearMonth.of(2026, 6));
        long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);

        assertThat(result.failed()).isEmpty();
        assertThat(result.existing()).isEmpty();
        assertThat(result.created()).hasSize(CUSTOMERS);
        assertThat(elapsedMs).as("billing took %d ms", elapsedMs).isLessThan(60_000L);
    }

    private static List<Object[]> names() {
        List<Object[]> rows = new ArrayList<>(CUSTOMERS);
        for (int i = 0; i < CUSTOMERS; i++) {
            rows.add(new Object[] {"Customer " + i});
        }
        return rows;
    }

    private void insertTransactions(List<Long> customerIds) {
        String[] types = {"WIRE", "CHEQUE", "ACH"};
        Date booked = Date.valueOf(LocalDate.of(2026, 6, 15));
        List<Object[]> rows = new ArrayList<>(CUSTOMERS * TRANSACTIONS_PER_CUSTOMER);
        for (Long customerId : customerIds) {
            for (int n = 0; n < TRANSACTIONS_PER_CUSTOMER; n++) {
                rows.add(new Object[] {customerId, types[n % types.length], booked});
            }
        }
        jdbc.batchUpdate(
                "insert into bank_transaction(customer_id, payment_type, amount, transaction_date) values (?, ?, 10.00, ?)",
                rows);
    }
}
