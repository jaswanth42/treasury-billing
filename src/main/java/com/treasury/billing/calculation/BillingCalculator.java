package com.treasury.billing.calculation;

import com.treasury.billing.domain.FeeType;
import com.treasury.billing.domain.PaymentType;
import com.treasury.billing.money.Amounts;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Turns counts, prices, a balance and a rate into invoice figures.
 * Prices are chosen by the caller. This class does not look them up,
 * so a later price change cannot rewrite a result that was already saved.
 */
public final class BillingCalculator {

    private static final BigDecimal MONTHS_IN_YEAR = new BigDecimal("12");

    private BillingCalculator() {
    }

    public static InvoiceDraft calculate(
            Map<PaymentType, Integer> counts,
            Map<FeeType, BigDecimal> unitPrices,
            BigDecimal averageBalance,
            BigDecimal annualRate) {
        List<LineDraft> lines = new ArrayList<>();
        BigDecimal gross = Amounts.ZERO;
        int lineNumber = 1;

        for (PaymentType type : PaymentType.values()) {
            int quantity = counts.getOrDefault(type, 0);
            BigDecimal unitPrice = money(unitPrices.get(FeeType.from(type)));
            BigDecimal total = unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
            lines.add(new LineDraft(lineNumber++, FeeType.from(type).description(), quantity, unitPrice, total));
            gross = gross.add(total);
        }

        BigDecimal monthlyPrice = money(unitPrices.get(FeeType.MONTHLY));
        BigDecimal monthlyTotal = monthlyPrice.setScale(2, RoundingMode.HALF_UP);
        lines.add(new LineDraft(lineNumber, FeeType.MONTHLY.description(), 1, monthlyPrice, monthlyTotal));
        gross = gross.add(monthlyTotal).setScale(2, RoundingMode.HALF_UP);

        BigDecimal balance = averageBalance == null ? Amounts.ZERO : averageBalance;
        BigDecimal credit = balance.multiply(annualRate).divide(MONTHS_IN_YEAR, 2, RoundingMode.HALF_UP);
        BigDecimal due = gross.subtract(credit);
        if (due.signum() < 0) {
            due = Amounts.ZERO;
        } else {
            due = due.setScale(2, RoundingMode.HALF_UP);
        }
        return new InvoiceDraft(gross, credit, due, List.copyOf(lines));
    }

    private static BigDecimal money(BigDecimal unitPrice) {
        return unitPrice.setScale(2, RoundingMode.HALF_UP);
    }
}
