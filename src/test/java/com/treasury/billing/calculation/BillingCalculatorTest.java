package com.treasury.billing.calculation;

import static org.assertj.core.api.Assertions.assertThat;

import com.treasury.billing.domain.FeeType;
import com.treasury.billing.domain.PaymentType;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BillingCalculatorTest {

    @Test
    void pricesTheWorkedExample() {
        Map<PaymentType, Integer> counts = new EnumMap<>(PaymentType.class);
        counts.put(PaymentType.WIRE, 10);
        counts.put(PaymentType.CHEQUE, 40);

        InvoiceDraft draft = BillingCalculator.calculate(counts, samplePrices(), money("120000.00"), money("0.03"));

        assertThat(draft.gross()).isEqualByComparingTo("950.00");
        assertThat(draft.credit()).isEqualByComparingTo("300.00");
        assertThat(draft.due()).isEqualByComparingTo("650.00");
        assertThat(draft.lines()).extracting(LineDraft::description, LineDraft::quantity, LineDraft::total)
                .containsExactly(
                        tuple("Wire transfers", 10, money("250.00")),
                        tuple("Cheques", 40, money("200.00")),
                        tuple("ACH payments", 0, money("0.00")),
                        tuple("Monthly account fee", 1, money("500.00")));
    }

    @Test
    void chargesTheMonthlyFeeWhenThereAreNoTransactions() {
        InvoiceDraft draft = BillingCalculator.calculate(Map.of(), samplePrices(), money("0.00"), money("0.03"));

        assertThat(draft.gross()).isEqualByComparingTo("500.00");
        assertThat(draft.credit()).isEqualByComparingTo("0.00");
        assertThat(draft.due()).isEqualByComparingTo("500.00");
        assertThat(draft.lines()).allMatch(line -> line.quantity() == 0 || line.description().equals("Monthly account fee"));
    }

    @Test
    void missingBalanceEarnsNoCredit() {
        InvoiceDraft draft = BillingCalculator.calculate(Map.of(PaymentType.WIRE, 1), samplePrices(), null, money("0.03"));

        assertThat(draft.credit()).isEqualByComparingTo("0.00");
        assertThat(draft.due()).isEqualByComparingTo(draft.gross());
    }

    @Test
    void creditLargerThanTheGrossTotalMakesTheAmountDueZero() {
        InvoiceDraft draft = BillingCalculator.calculate(Map.of(), samplePrices(), money("1000000.00"), money("0.12"));

        assertThat(draft.gross()).isEqualByComparingTo("500.00");
        assertThat(draft.credit()).isEqualByComparingTo("10000.00");
        assertThat(draft.due()).isEqualByComparingTo("0.00");
    }

    @Test
    void roundsTheCreditHalfUpToTwoDecimalPlaces() {
        InvoiceDraft roundUp = BillingCalculator.calculate(Map.of(), samplePrices(), money("1.00"), money("0.06"));
        InvoiceDraft roundDown = BillingCalculator.calculate(Map.of(), samplePrices(), money("1.00"), money("0.048"));

        assertThat(roundUp.credit()).isEqualByComparingTo("0.01");
        assertThat(roundDown.credit()).isEqualByComparingTo("0.00");
    }

    private static Map<FeeType, BigDecimal> samplePrices() {
        Map<FeeType, BigDecimal> prices = new EnumMap<>(FeeType.class);
        prices.put(FeeType.WIRE, money("25.00"));
        prices.put(FeeType.CHEQUE, money("5.00"));
        prices.put(FeeType.ACH, money("1.00"));
        prices.put(FeeType.MONTHLY, money("500.00"));
        return prices;
    }

    private static BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    private static org.assertj.core.groups.Tuple tuple(String description, int quantity, BigDecimal total) {
        return org.assertj.core.groups.Tuple.tuple(description, quantity, total);
    }
}
