package com.treasury.billing.web;

import com.treasury.billing.money.Months;
import com.treasury.billing.service.BillingRunResult;
import com.treasury.billing.service.BillingRunService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/billing-runs")
public class BillingController {

    private final BillingRunService billing;

    public BillingController(BillingRunService billing) {
        this.billing = billing;
    }

    @PostMapping
    public BillingRunResult run(@Valid @RequestBody BillingRunRequest request) {
        return billing.billMonth(Months.parse(request.month()));
    }

    public record BillingRunRequest(@NotBlank String month) {
    }
}
