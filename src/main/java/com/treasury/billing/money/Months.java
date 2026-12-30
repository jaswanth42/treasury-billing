package com.treasury.billing.money;

import com.treasury.billing.error.BadRequestException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;

public final class Months {

    private Months() {
    }

    public static YearMonth parse(String text) {
        if (text == null || text.isBlank()) {
            throw new BadRequestException("Month must be YYYY-MM");
        }
        try {
            return YearMonth.parse(text.trim());
        } catch (DateTimeParseException ex) {
            throw new BadRequestException("Month must be YYYY-MM");
        }
    }

    public static void requireFirstDay(LocalDate date, String field) {
        if (date == null) {
            throw new BadRequestException(field + " is required");
        }
        if (date.getDayOfMonth() != 1) {
            throw new BadRequestException(field + " must be the first day of a month");
        }
    }

    public static LocalDate start(YearMonth month) {
        try {
            return month.atDay(1);
        } catch (DateTimeException ex) {
            throw new BadRequestException("Month must be YYYY-MM");
        }
    }
}
