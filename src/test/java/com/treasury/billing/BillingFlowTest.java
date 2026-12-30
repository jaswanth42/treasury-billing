package com.treasury.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.treasury.billing.repository.InvoiceRepository;
import com.treasury.billing.service.BillingRunResult;
import com.treasury.billing.service.BillingRunService;
import com.treasury.billing.service.InvoiceDetails;
import java.time.YearMonth;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class BillingFlowTest extends PostgresTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private BillingRunService billingRunService;

    @Autowired
    private InvoiceRepository invoices;

    @AfterEach
    void deleteRows() {
        jdbc.update("delete from invoice_line");
        jdbc.update("delete from invoice");
        jdbc.update("delete from bank_transaction");
        jdbc.update("delete from average_balance");
        jdbc.update("delete from price");
        jdbc.update("delete from credit_rate");
        jdbc.update("delete from customer");
    }

    @Test
    void billsTheWorkedExample() throws Exception {
        long customerId = createCustomer("Northwind Traders");
        standardPrices("2026-01-01");
        repeat(10, () -> postTransaction(customerId, "WIRE", "1000.00", "2026-01-15"));
        repeat(40, () -> postTransaction(customerId, "CHEQUE", "500.00", "2026-01-20"));
        setBalance(customerId, "2026-01", "120000.00");

        BillingRunResult result = bill("2026-01");

        assertThat(result.failed()).isEmpty();
        assertThat(result.existing()).isEmpty();
        InvoiceDetails invoice = result.created().get(0);
        assertThat(invoice.customerId()).isEqualTo(customerId);
        assertThat(invoice.gross()).isEqualByComparingTo("950.00");
        assertThat(invoice.credit()).isEqualByComparingTo("300.00");
        assertThat(invoice.due()).isEqualByComparingTo("650.00");
        assertThat(invoice.lines()).extracting(line -> line.description(), line -> line.quantity(), line -> line.total())
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("Wire transfers", 10, new java.math.BigDecimal("250.00")),
                        org.assertj.core.groups.Tuple.tuple("Cheques", 40, new java.math.BigDecimal("200.00")),
                        org.assertj.core.groups.Tuple.tuple("ACH payments", 0, new java.math.BigDecimal("0.00")),
                        org.assertj.core.groups.Tuple.tuple("Monthly account fee", 1, new java.math.BigDecimal("500.00")));

        InvoiceDetails loaded = read(
                mockMvc.perform(get("/invoices/" + invoice.id())).andExpect(status().isOk()),
                InvoiceDetails.class);
        assertThat(loaded.due()).isEqualByComparingTo("650.00");
    }

    @Test
    void chargesTheMonthlyFeeWhenTheCustomerHasNoTransactionsAndNoBalance() throws Exception {
        long customerId = createCustomer("Quiet Account");
        standardPrices("2026-01-01");

        InvoiceDetails invoice = onlyInvoice(bill("2026-01"), customerId);

        assertThat(invoice.gross()).isEqualByComparingTo("500.00");
        assertThat(invoice.credit()).isEqualByComparingTo("0.00");
        assertThat(invoice.due()).isEqualByComparingTo("500.00");
    }

    @Test
    void recordedTransactionsWithNoBalanceEarnNoCredit() throws Exception {
        long customerId = createCustomer("No Balance");
        standardPrices("2026-01-01");
        postTransaction(customerId, "ACH", "20.00", "2026-01-04");

        InvoiceDetails invoice = onlyInvoice(bill("2026-01"), customerId);

        assertThat(invoice.credit()).isEqualByComparingTo("0.00");
        assertThat(invoice.due()).isEqualByComparingTo("501.00");
    }

    @Test
    void unusedCreditDoesNotCarryIntoTheNextMonth() throws Exception {
        long customerId = createCustomer("Large Balance");
        standardPrices("2026-04-01");
        replaceCreditRate("2026-04-01", "0.12");
        setBalance(customerId, "2026-04", "1000000.00");

        InvoiceDetails april = onlyInvoice(bill("2026-04"), customerId);
        InvoiceDetails may = onlyInvoice(bill("2026-05"), customerId);

        assertThat(april.credit()).isEqualByComparingTo("10000.00");
        assertThat(april.due()).isEqualByComparingTo("0.00");
        assertThat(may.credit()).isEqualByComparingTo("0.00");
        assertThat(may.due()).isEqualByComparingTo("500.00");
    }

    @Test
    void runningAMonthAgainReturnsTheSameInvoice() throws Exception {
        long customerId = createCustomer("Repeat");
        standardPrices("2026-01-01");
        postTransaction(customerId, "WIRE", "10.00", "2026-01-02");

        BillingRunResult firstRun = bill("2026-01");
        InvoiceDetails first = onlyInvoice(firstRun, customerId);
        BillingRunResult secondRun = bill("2026-01");
        InvoiceDetails second = onlyInvoice(secondRun, customerId);

        assertThat(firstRun.created()).extracting(InvoiceDetails::id).containsExactly(first.id());
        assertThat(firstRun.existing()).isEmpty();
        assertThat(secondRun.created()).isEmpty();
        assertThat(secondRun.existing()).extracting(InvoiceDetails::id).containsExactly(first.id());
        assertThat(second.id()).isEqualTo(first.id());
        assertThat(second.createdAt()).isEqualTo(first.createdAt());
        assertThat(invoices.count()).isEqualTo(1);
    }

    @Test
    void aLaterPriceChangeLeavesTheIssuedInvoiceUnchanged() throws Exception {
        long customerId = createCustomer("Price Change");
        standardPrices("2026-01-01");
        repeat(10, () -> postTransaction(customerId, "WIRE", "10.00", "2026-01-08"));

        InvoiceDetails january = onlyInvoice(bill("2026-01"), customerId);
        mockMvc.perform(post("/prices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"WIRE\",\"amount\":99.00,\"effectiveFrom\":\"2026-02-01\"}"))
                .andExpect(status().isCreated());

        InvoiceDetails januaryAgain = onlyInvoice(bill("2026-01"), customerId);
        InvoiceDetails february = onlyInvoice(bill("2026-02"), customerId);

        assertThat(januaryAgain.id()).isEqualTo(january.id());
        assertThat(unitPrice(januaryAgain, "Wire transfers")).isEqualByComparingTo("25.00");
        assertThat(unitPrice(february, "Wire transfers")).isEqualByComparingTo("99.00");
        assertThat(unitPrice(reload(january.id()), "Wire transfers")).isEqualByComparingTo("25.00");
    }

    @Test
    void aCustomerAddedLaterIsBilledOnTheNextRun() throws Exception {
        long firstId = createCustomer("First");
        standardPrices("2026-01-01");
        InvoiceDetails first = onlyInvoice(bill("2026-01"), firstId);

        long secondId = createCustomer("Second");
        BillingRunResult again = bill("2026-01");

        assertThat(again.failed()).isEmpty();
        assertThat(again.existing()).extracting(InvoiceDetails::id).containsExactly(first.id());
        assertThat(again.created()).extracting(InvoiceDetails::customerId).containsExactly(secondId);
        assertThat(onlyInvoice(again, secondId).id()).isNotEqualTo(first.id());
    }

    @Test
    void twoRunsAtTheSameTimeProduceOneInvoice() throws Exception {
        createCustomer("Concurrent");
        standardPrices("2026-03-01");
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            java.util.concurrent.CountDownLatch ready = new java.util.concurrent.CountDownLatch(2);
            java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
            Callable<BillingRunResult> call = () -> {
                ready.countDown();
                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("billing runs did not start together");
                }
                return billingRunService.billMonth(YearMonth.of(2026, 3));
            };
            Future<BillingRunResult> first = pool.submit(call);
            Future<BillingRunResult> second = pool.submit(call);
            if (!ready.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("billing runs were not ready");
            }
            start.countDown();
            BillingRunResult a = first.get(60, TimeUnit.SECONDS);
            BillingRunResult b = second.get(60, TimeUnit.SECONDS);

            assertThat(a.failed()).isEmpty();
            assertThat(b.failed()).isEmpty();
            assertThat(a.created().size() + a.existing().size()).isEqualTo(1);
            assertThat(b.created().size() + b.existing().size()).isEqualTo(1);
            assertThat(a.created().size() + b.created().size()).isEqualTo(1);
            assertThat(a.existing().size() + b.existing().size()).isEqualTo(1);
            assertThat(soleInvoice(a).id()).isEqualTo(soleInvoice(b).id());
            assertThat(invoices.count()).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void rejectsATransactionAndABalanceInABilledMonth() throws Exception {
        long customerId = createCustomer("Closed Month");
        standardPrices("2026-01-01");
        bill("2026-01");

        mockMvc.perform(post("/customers/" + customerId + "/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"WIRE\",\"amount\":10.00,\"date\":\"2026-01-31\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(put("/customers/" + customerId + "/balances/2026-01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"averageBalance\":10.00}"))
                .andExpect(status().isConflict());
        postTransaction(customerId, "WIRE", "10.00", "2026-02-01");
        assertThat(invoices.count()).isEqualTo(1);
    }

    @Test
    void listsInvoicesWithTheNewestMonthFirst() throws Exception {
        long customerId = createCustomer("History");
        standardPrices("2026-01-01");
        long january = onlyInvoice(bill("2026-01"), customerId).id();
        long february = onlyInvoice(bill("2026-02"), customerId).id();

        List<InvoiceDetails> listed = objectMapper.readValue(
                mockMvc.perform(get("/customers/" + customerId + "/invoices"))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                objectMapper.getTypeFactory().constructCollectionType(List.class, InvoiceDetails.class));

        assertThat(listed).extracting(InvoiceDetails::id).containsExactly(february, january);
    }

    @Test
    void listsCustomersTransactionsAndAMonthBalance() throws Exception {
        long alpha = createCustomer("Alpha Bank");
        long beta = createCustomer("Beta Treasury");
        postTransaction(alpha, "WIRE", "10.00", "2026-01-02");
        postTransaction(alpha, "ACH", "20.00", "2026-01-10");
        setBalance(alpha, "2026-01", "1000.00");

        mockMvc.perform(get("/customers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Alpha Bank"))
                .andExpect(jsonPath("$[1].name").value("Beta Treasury"));
        mockMvc.perform(get("/customers").param("name", "aLph"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(alpha));
        mockMvc.perform(get("/customers").param("name", "   "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/customers/" + beta + "/transactions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/customers/" + alpha + "/transactions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].type").value("ACH"))
                .andExpect(jsonPath("$[0].amount").value(20.0))
                .andExpect(jsonPath("$[1].type").value("WIRE"));

        mockMvc.perform(get("/customers/" + alpha + "/balances/2026-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value("2026-01"))
                .andExpect(jsonPath("$.averageBalance").value(1000.0));
        mockMvc.perform(get("/customers/" + alpha + "/balances/2026-02"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("No average balance is recorded for 2026-02"));
        mockMvc.perform(get("/customers/999999/transactions"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Customer 999999 was not found"));
        mockMvc.perform(get("/customers/999999/balances/2026-01"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Customer 999999 was not found"));
    }

    @Test
    void rejectsInvalidInputAndUnknownRecords() throws Exception {
        mockMvc.perform(post("/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  \"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/customers/404")).andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        mockMvc.perform(post("/billing-runs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"month\":\"2026-13\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/prices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"WIRE\",\"amount\":1.00,\"effectiveFrom\":\"2026-01-15\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/prices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"WIRE\",\"amount\":-1.00,\"effectiveFrom\":\"2026-01-01\"}"))
                .andExpect(status().isBadRequest());

        long customerId = createCustomer("Validation");
        mockMvc.perform(post("/customers/" + customerId + "/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"WIRE\",\"amount\":0,\"date\":\"2026-01-01\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/customers/" + customerId + "/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"WIRE\",\"amount\":1.234,\"date\":\"2026-01-01\"}"))
                .andExpect(status().isBadRequest());

        standardPrices("2026-01-01");
        mockMvc.perform(post("/prices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"WIRE\",\"amount\":25.00,\"effectiveFrom\":\"2026-01-01\"}"))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/billing-runs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"month\":\"2025-01\"}"))
                .andExpect(status().isBadRequest());
        assertThat(invoices.count()).isZero();
    }

    @Test
    void responsesCarrySecurityHeaders() throws Exception {
        mockMvc.perform(post("/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Header Co\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Cache-Control", "no-store"));
    }

    private void standardPrices(String effectiveFrom) throws Exception {
        addPrice("WIRE", "25.00", effectiveFrom);
        addPrice("CHEQUE", "5.00", effectiveFrom);
        addPrice("ACH", "1.00", effectiveFrom);
        addPrice("MONTHLY", "500.00", effectiveFrom);
        mockMvc.perform(post("/credit-rates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"annualRate\":0.03,\"effectiveFrom\":\"" + effectiveFrom + "\"}"))
                .andExpect(status().isCreated());
    }

    private void replaceCreditRate(String effectiveFrom, String annualRate) throws Exception {
        jdbc.update("delete from credit_rate");
        mockMvc.perform(post("/credit-rates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"annualRate\":" + annualRate + ",\"effectiveFrom\":\"" + effectiveFrom + "\"}"))
                .andExpect(status().isCreated());
    }

    private void addPrice(String type, String amount, String effectiveFrom) throws Exception {
        mockMvc.perform(post("/prices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"" + type + "\",\"amount\":" + amount + ",\"effectiveFrom\":\"" + effectiveFrom + "\"}"))
                .andExpect(status().isCreated());
    }

    private long createCustomer(String name) throws Exception {
        JsonNode body = objectMapper.readTree(mockMvc.perform(post("/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString());
        return body.get("id").asLong();
    }

    private void postTransaction(long customerId, String type, String amount, String date) throws Exception {
        mockMvc.perform(post("/customers/" + customerId + "/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"" + type + "\",\"amount\":" + amount + ",\"date\":\"" + date + "\"}"))
                .andExpect(status().isCreated());
    }

    private void setBalance(long customerId, String month, String averageBalance) throws Exception {
        mockMvc.perform(put("/customers/" + customerId + "/balances/" + month)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"averageBalance\":" + averageBalance + "}"))
                .andExpect(status().isOk());
    }

    private BillingRunResult bill(String month) throws Exception {
        return read(mockMvc.perform(post("/billing-runs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"month\":\"" + month + "\"}"))
                .andExpect(status().isOk()), BillingRunResult.class);
    }

    private InvoiceDetails reload(long invoiceId) throws Exception {
        return read(mockMvc.perform(get("/invoices/" + invoiceId)).andExpect(status().isOk()), InvoiceDetails.class);
    }

    private <T> T read(org.springframework.test.web.servlet.ResultActions actions, Class<T> type) throws Exception {
        MvcResult result = actions.andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), type);
    }

    private static InvoiceDetails onlyInvoice(BillingRunResult result, long customerId) {
        assertThat(result.failed()).isEmpty();
        return java.util.stream.Stream.concat(result.created().stream(), result.existing().stream())
                .filter(invoice -> invoice.customerId().equals(customerId))
                .findFirst()
                .orElseThrow();
    }

    private static InvoiceDetails soleInvoice(BillingRunResult result) {
        java.util.List<InvoiceDetails> all = new java.util.ArrayList<>();
        all.addAll(result.created());
        all.addAll(result.existing());
        assertThat(all).hasSize(1);
        return all.get(0);
    }

    private static java.math.BigDecimal unitPrice(InvoiceDetails invoice, String description) {
        return invoice.lines().stream()
                .filter(line -> line.description().equals(description))
                .findFirst()
                .orElseThrow()
                .unitPrice();
    }

    private static void repeat(int times, ThrowingRunnable action) throws Exception {
        for (int i = 0; i < times; i++) {
            action.run();
        }
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }
}
