package com.ablsoft.inventory.service;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** The only place that knows how stock age is computed: days between purchase date and today. */
@Component
public class StockAgeCalculator {

    private final Clock clock;

    public StockAgeCalculator(Clock clock) {
        this.clock = clock;
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    public long stockAgeDays(LocalDate purchaseDate) {
        return ChronoUnit.DAYS.between(purchaseDate, today());
    }
}
