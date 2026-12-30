package com.treasury.billing.web;

import com.treasury.billing.domain.FeeType;
import com.treasury.billing.service.PriceDetails;
import com.treasury.billing.service.PricingService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/prices")
public class PriceController {

    private final PricingService pricing;

    public PriceController(PricingService pricing) {
        this.pricing = pricing;
    }

    @PostMapping
    public ResponseEntity<PriceDetails> add(@Valid @RequestBody AddPriceRequest request) {
        PriceDetails saved = pricing.addPrice(request.type(), request.amount(), request.effectiveFrom());
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    public record AddPriceRequest(
            @NotNull FeeType type,
            @NotNull @PositiveOrZero @Digits(integer = 17, fraction = 2) BigDecimal amount,
            @NotNull LocalDate effectiveFrom) {
    }
}
