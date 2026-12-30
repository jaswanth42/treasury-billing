package com.treasury.billing.money;

import com.treasury.billing.error.BadRequestException;
import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Amounts {

    public static final BigDecimal ZERO = new BigDecimal("0.00");

    private Amounts() {
    }

    public static BigDecimal positiveMoney(BigDecimal value, String field) {
        BigDecimal scaled = money(value, field);
        if (scaled.signum() <= 0) {
            throw new BadRequestException(field + " must be greater than zero");
        }
        return scaled;
    }

    public static BigDecimal nonNegativeMoney(BigDecimal value, String field) {
        BigDecimal scaled = money(value, field);
        if (scaled.signum() < 0) {
            throw new BadRequestException(field + " cannot be negative");
        }
        return scaled;
    }

    public static BigDecimal annualRate(BigDecimal value) {
        if (value == null) {
            throw new BadRequestException("Annual rate is required");
        }
        if (value.signum() < 0) {
            throw new BadRequestException("Annual rate cannot be negative");
        }
        BigDecimal normalized = value.stripTrailingZeros();
        if (normalized.scale() < 0) {
            normalized = normalized.setScale(0, RoundingMode.UNNECESSARY);
        }
        if (normalized.scale() > 8) {
            throw new BadRequestException("Annual rate must have at most 8 decimal places");
        }
        int integerDigits = normalized.precision() - normalized.scale();
        if (integerDigits > 4) {
            throw new BadRequestException("Annual rate is too large");
        }
        return normalized;
    }

    public static BigDecimal roundMoney(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal money(BigDecimal value, String field) {
        if (value == null) {
            throw new BadRequestException(field + " is required");
        }
        try {
            BigDecimal scaled = value.setScale(2, RoundingMode.UNNECESSARY);
            int integerDigits = scaled.precision() - scaled.scale();
            if (integerDigits > 17) {
                throw new BadRequestException(field + " is too large");
            }
            return scaled;
        } catch (ArithmeticException ex) {
            throw new BadRequestException(field + " must have at most 2 decimal places");
        }
    }
}
