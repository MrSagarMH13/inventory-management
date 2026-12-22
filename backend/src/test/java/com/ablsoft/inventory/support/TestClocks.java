package com.ablsoft.inventory.support;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

public final class TestClocks {

    public static final LocalDate TODAY = LocalDate.of(2026, 6, 30);
    public static final Clock FIXED = Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);

    private TestClocks() {
    }
}
