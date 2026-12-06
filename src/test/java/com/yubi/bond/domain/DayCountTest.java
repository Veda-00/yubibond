package com.yubi.bond.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class DayCountTest {

    @Test
    void actualActualCountsRealDaysIncludingLeapDay() {
        assertEquals(366, DayCount.ACT_ACT_ICMA.days(LocalDate.of(2023, 3, 1), LocalDate.of(2024, 3, 1)));
        assertEquals(365, DayCount.ACT_ACT_ICMA.days(LocalDate.of(2024, 3, 1), LocalDate.of(2025, 3, 1)));
        assertEquals(1, DayCount.ACT_ACT_ICMA.days(LocalDate.of(2024, 2, 28), LocalDate.of(2024, 2, 29)));
    }

    @Test
    void thirty360BondBasisRules() {
        // 30th -> 31st: both become 30
        assertEquals(60, DayCount.THIRTY_360_BOND_BASIS.days(LocalDate.of(2024, 1, 30), LocalDate.of(2024, 3, 31)));
        // d1 = 29, d2 = 31 stays 31 under bond basis
        assertEquals(62, DayCount.THIRTY_360_BOND_BASIS.days(LocalDate.of(2024, 1, 29), LocalDate.of(2024, 3, 31)));
        // d1 = 31 -> 30
        assertEquals(60, DayCount.THIRTY_360_BOND_BASIS.days(LocalDate.of(2024, 1, 31), LocalDate.of(2024, 3, 30)));
        // full year is 360
        assertEquals(360, DayCount.THIRTY_360_BOND_BASIS.days(LocalDate.of(2023, 5, 15), LocalDate.of(2024, 5, 15)));
        // no February EOM adjustment: Feb 28 -> Mar 28 is 30
        assertEquals(30, DayCount.THIRTY_360_BOND_BASIS.days(LocalDate.of(2023, 2, 28), LocalDate.of(2023, 3, 28)));
    }

    @Test
    void thirtyE360Rules() {
        // d2 = 31 always becomes 30
        assertEquals(61, DayCount.THIRTY_E_360.days(LocalDate.of(2024, 1, 29), LocalDate.of(2024, 3, 31)));
        assertEquals(360, DayCount.THIRTY_E_360.days(LocalDate.of(2023, 5, 31), LocalDate.of(2024, 5, 31)));
    }

    @Test
    void parseAcceptsSupportedAliases() {
        assertEquals(DayCount.ACT_ACT_ICMA, DayCount.parse("act/act_icma"));
        assertEquals(DayCount.THIRTY_360_BOND_BASIS, DayCount.parse(" thirty_360_bond_basis "));
        assertEquals(DayCount.THIRTY_E_360, DayCount.parse("thirty-e-360"));
    }

    @Test
    void parseRejectsUnsupportedConventions() {
        assertThrows(InvalidBondException.class, () -> DayCount.parse("ACT/365F"));
        assertThrows(InvalidBondException.class, () -> DayCount.parse("ACT/360"));
        assertThrows(InvalidBondException.class, () -> DayCount.parse("NOPE"));
        assertThrows(InvalidBondException.class, () -> DayCount.parse(null));
        assertThrows(InvalidBondException.class, () -> DayCount.parse("  "));
    }
}
