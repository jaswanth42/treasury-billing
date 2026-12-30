package com.treasury.billing.service;

import com.treasury.billing.domain.CreditRate;
import com.treasury.billing.domain.FeeType;
import com.treasury.billing.domain.Price;
import com.treasury.billing.error.BadRequestException;
import com.treasury.billing.error.ConflictException;
import com.treasury.billing.money.Amounts;
import com.treasury.billing.money.Months;
import com.treasury.billing.repository.CreditRateRepository;
import com.treasury.billing.repository.PriceRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PricingService {

    private final PriceRepository prices;
    private final CreditRateRepository creditRates;

    public PricingService(PriceRepository prices, CreditRateRepository creditRates) {
        this.prices = prices;
        this.creditRates = creditRates;
    }

    @Transactional
    public PriceDetails addPrice(FeeType type, BigDecimal amount, LocalDate effectiveFrom) {
        if (type == null) {
            throw new BadRequestException("Type is required");
        }
        Months.requireFirstDay(effectiveFrom, "Effective from");
        BigDecimal scaled = Amounts.nonNegativeMoney(amount, "Amount");
        if (prices.existsByFeeTypeAndEffectiveFrom(type, effectiveFrom)) {
            throw new ConflictException("A " + type + " price already starts on " + effectiveFrom);
        }
        try {
            Price saved = prices.saveAndFlush(new Price(type, scaled, effectiveFrom));
            return new PriceDetails(saved.getId(), type, scaled, effectiveFrom);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("A " + type + " price already starts on " + effectiveFrom);
        }
    }

    @Transactional
    public CreditRateDetails addCreditRate(BigDecimal annualRate, LocalDate effectiveFrom) {
        Months.requireFirstDay(effectiveFrom, "Effective from");
        BigDecimal rate = Amounts.annualRate(annualRate);
        if (creditRates.existsByEffectiveFrom(effectiveFrom)) {
            throw new ConflictException("A credit rate already starts on " + effectiveFrom);
        }
        try {
            CreditRate saved = creditRates.saveAndFlush(new CreditRate(rate, effectiveFrom));
            return new CreditRateDetails(saved.getId(), rate, effectiveFrom);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("A credit rate already starts on " + effectiveFrom);
        }
    }

    @Transactional(readOnly = true)
    public Map<FeeType, BigDecimal> pricesInEffect(LocalDate day) {
        Map<FeeType, BigDecimal> chosen = new EnumMap<>(FeeType.class);
        for (Price price : prices.findByEffectiveFromLessThanEqualOrderByEffectiveFromDesc(day)) {
            chosen.putIfAbsent(price.getFeeType(), price.getAmount());
        }
        List<String> missing = new ArrayList<>();
        for (FeeType type : FeeType.values()) {
            if (!chosen.containsKey(type)) {
                missing.add(type.name());
            }
        }
        if (!missing.isEmpty()) {
            throw new BadRequestException("No price in effect on " + day + " for " + String.join(", ", missing));
        }
        return chosen;
    }

    @Transactional(readOnly = true)
    public BigDecimal creditRateInEffect(LocalDate day) {
        return creditRates.findFirstByEffectiveFromLessThanEqualOrderByEffectiveFromDesc(day)
                .map(CreditRate::getAnnualRate)
                .orElseThrow(() -> new BadRequestException("No earnings credit rate in effect on " + day));
    }
}
