package com.yubi.bond.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

final class TestBonds {
    private TestBonds() {
    }

    static BondSpec bond(String face, String rate, int freq, LocalDate maturity, DayCount dc) {
        return new BondSpec(new BigDecimal(face), new BigDecimal(rate), freq, maturity, dc);
    }

    static BigDecimal bd(String s) {
        return new BigDecimal(s);
    }
}
