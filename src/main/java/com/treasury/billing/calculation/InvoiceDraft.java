package com.treasury.billing.calculation;

import java.math.BigDecimal;
import java.util.List;

public record InvoiceDraft(BigDecimal gross, BigDecimal credit, BigDecimal due, List<LineDraft> lines) {
}
