package com.treasury.billing.web;

import com.treasury.billing.service.CreditRateDetails;
import com.treasury.billing.service.PricingService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/credit-rates")
public class CreditRateController {

    private final PricingService pricing;

    public CreditRateController(PricingService pricing) {
        this.pricing = pricing;
    }

    @PostMapping
    public ResponseEntity<CreditRateDetails> add(@Valid @RequestBody AddCreditRateRequest request) {
        CreditRateDetails saved = pricing.addCreditRate(request.annualRate(), request.effectiveFrom());
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    public record AddCreditRateRequest(
            @NotNull @DecimalMin("0.0") @Digits(integer = 4, fraction = 8) BigDecimal annualRate,
            @NotNull LocalDate effectiveFrom) {
    }
}
