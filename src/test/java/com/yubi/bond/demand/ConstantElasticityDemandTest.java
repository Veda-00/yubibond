package com.yubi.bond.demand;

import static org.junit.jupiter.api.Assertions.*;

import com.yubi.bond.demand.ConstantElasticityDemand.RevenueResponse;
import com.yubi.bond.domain.InvalidBondException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ConstantElasticityDemandTest {

    private static BigDecimal bd(String s) {
        return new BigDecimal(s);
    }

    private static ConstantElasticityDemand model(String q0, String p0, String eps) {
        return new ConstantElasticityDemand(bd(q0), bd(p0), bd(eps));
    }

    // ---- formula ----------------------------------------------------------------------------------

    @Test
    void quantityAtReferencePriceEqualsQ0() {
        assertEquals(0, model("1000", "98.5", "1.7").quantity(bd("98.5")).compareTo(bd("1000")));
    }

    @Test
    void integerElasticityClosedForm() {
        ConstantElasticityDemand m = model("1000", "100", "2");
        assertEquals(bd("250.00000000"), m.quantity(bd("200")));   // 1000 * 2^-2
        assertEquals(bd("4000.00000000"), m.quantity(bd("50")));   // 1000 * 0.5^-2
        assertEquals(bd("1000.00000000"), m.quantity(bd("100")));
    }

    @Test
    void fractionalElasticityAgreesWithDoubleMath() {
        ConstantElasticityDemand m = model("500", "100", "1.35");
        for (String p : new String[]{"60", "99.99", "101.5", "140", "250"}) {
            double expected = 500 * Math.pow(Double.parseDouble(p) / 100.0, -1.35);
            assertEquals(expected, m.quantity(bd(p)).doubleValue(), 1e-6, p);
        }
    }

    @Test
    void quantityStrictlyDecreasesInPrice() {
        ConstantElasticityDemand m = model("1000", "100", "0.6");
        BigDecimal prev = null;
        for (int p = 10; p <= 400; p += 10) {
            BigDecimal q = m.quantity(BigDecimal.valueOf(p));
            if (prev != null) {
                assertTrue(q.compareTo(prev) < 0, "p=" + p);
            }
            prev = q;
        }
    }

    @Test
    void localElasticityHoldsForSmallPriceChange() {
        // +1% price => about -epsilon % quantity (exactly 1.01^-eps - 1)
        ConstantElasticityDemand m = model("1000", "100", "1.5");
        DemandPoint pt = m.at(bd("101"));
        assertEquals(-1.5, pt.quantityChangePct().doubleValue(), 0.02);
        assertEquals((Math.pow(1.01, -1.5) - 1) * 100, pt.quantityChangePct().doubleValue(), 1e-7);
    }

    // ---- revenue behaviour -------------------------------------------------------------------------------

    @Test
    void unitElasticityKeepsRevenueConstant() {
        ConstantElasticityDemand m = model("1000", "100", "1");
        assertEquals(RevenueResponse.CONSTANT, m.revenueResponse());
        for (String p : new String[]{"25", "80", "100", "130", "400"}) {
            assertEquals(0.0, m.revenue(bd(p)).subtract(bd("100000")).doubleValue(), 1e-6, p);
        }
        assertEquals(0.0, m.at(bd("130")).revenueChangePct().doubleValue(), 1e-6);
    }

    @Test
    void elasticDemandRevenueFallsAsPriceRises() {
        ConstantElasticityDemand m = model("1000", "100", "2");
        assertEquals(RevenueResponse.DECREASES_WITH_PRICE, m.revenueResponse());
        assertTrue(m.revenue(bd("110")).compareTo(m.revenue(bd("100"))) < 0);
        assertEquals(bd("50000.00000000"), m.revenue(bd("200"))); // 200 * 250
    }

    @Test
    void inelasticDemandRevenueRisesAsPriceRises() {
        ConstantElasticityDemand m = model("1000", "100", "0.5");
        assertEquals(RevenueResponse.INCREASES_WITH_PRICE, m.revenueResponse());
        assertTrue(m.revenue(bd("110")).compareTo(m.revenue(bd("100"))) > 0);
        assertTrue(m.at(bd("110")).revenueChangePct().signum() > 0);
    }

    // ---- inverse / curve ------------------------------------------------------------------------------------

    @Test
    void inverseDemandRoundTrips() {
        ConstantElasticityDemand m = model("1000", "100", "1.8");
        for (String p : new String[]{"40", "99", "100", "123.45", "900"}) {
            BigDecimal q = m.quantity(bd(p));
            // q is rounded to 8 dp, so the round trip is exact only to that resolution
            assertEquals(Double.parseDouble(p), m.priceForQuantity(q).doubleValue(), 1e-5, p);
        }
        assertEquals(0, m.priceForQuantity(bd("1000")).compareTo(bd("100")));
    }

    @Test
    void curveReturnsOnePointPerPriceInOrder() {
        ConstantElasticityDemand m = model("1000", "100", "2");
        List<DemandPoint> pts = m.curve(List.of(bd("50"), bd("100"), bd("200")));
        assertEquals(3, pts.size());
        assertEquals(bd("4000.00000000"), pts.get(0).quantity());
        assertEquals(bd("-75.00000000"), pts.get(2).quantityChangePct());
        assertEquals(bd("0E-8"), pts.get(1).quantityChangePct());
    }

    // ---- precision / determinism ----------------------------------------------------------------------------

    @Test
    void outputsAreEightDecimalPlacesAndDeterministic() {
        ConstantElasticityDemand m = model("123.456", "7.89", "1.234");
        DemandPoint a = m.at(bd("9.87"));
        assertEquals(a, m.at(bd("9.87")));
        assertEquals(8, a.quantity().scale());
        assertEquals(8, a.revenue().scale());
        assertEquals(8, a.quantityChangePct().scale());
    }

    @Test
    void extremeButAllowedRatiosAreComputed() {
        ConstantElasticityDemand m = model("1", "1", "20");
        assertDoesNotThrow(() -> m.quantity(bd("1000000")));  // ratio 1e6 boundary
        assertDoesNotThrow(() -> m.quantity(bd("0.000001"))); // ratio 1e-6 boundary
        assertTrue(m.quantity(bd("1000000")).signum() >= 0);
    }

    // ---- validation -------------------------------------------------------------------------------------------

    @Test
    void invalidModelParametersRejected() {
        assertThrows(InvalidBondException.class, () -> new ConstantElasticityDemand(null, bd("1"), bd("1")));
        assertThrows(InvalidBondException.class, () -> model("0", "100", "1"));
        assertThrows(InvalidBondException.class, () -> model("-5", "100", "1"));
        assertThrows(InvalidBondException.class, () -> new ConstantElasticityDemand(bd("1"), null, bd("1")));
        assertThrows(InvalidBondException.class, () -> model("1", "0", "1"));
        assertThrows(InvalidBondException.class, () -> model("1", "-100", "1"));
        assertThrows(InvalidBondException.class, () -> new ConstantElasticityDemand(bd("1"), bd("1"), null));
        assertThrows(InvalidBondException.class, () -> model("1", "100", "0"));
        assertThrows(InvalidBondException.class, () -> model("1", "100", "-1.2"));
        assertThrows(InvalidBondException.class, () -> model("1", "100", "20.0001"));
        assertDoesNotThrow(() -> model("1", "100", "20"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "-0.0001"})
    void nonPositivePricesRejected(String p) {
        assertThrows(InvalidBondException.class, () -> model("1000", "100", "1").quantity(bd(p)));
        assertThrows(InvalidBondException.class, () -> model("1000", "100", "1").revenue(bd(p)));
    }

    @Test
    void nullPriceAndOutOfRangeRatioRejected() {
        ConstantElasticityDemand m = model("1000", "100", "1");
        assertThrows(InvalidBondException.class, () -> m.quantity(null));
        assertThrows(InvalidBondException.class, () -> m.quantity(bd("100000001")));  // ratio > 1e6
        assertThrows(InvalidBondException.class, () -> m.quantity(bd("0.00009")));    // ratio < 1e-6
    }

    @Test
    void invalidCurveAndInverseInputsRejected() {
        ConstantElasticityDemand m = model("1000", "100", "1");
        assertThrows(InvalidBondException.class, () -> m.curve(null));
        assertThrows(InvalidBondException.class, () -> m.curve(List.of()));
        List<BigDecimal> tooMany = new ArrayList<>();
        for (int i = 0; i < 201; i++) {
            tooMany.add(bd("100"));
        }
        assertThrows(InvalidBondException.class, () -> m.curve(tooMany));
        assertDoesNotThrow(() -> m.curve(tooMany.subList(0, 200)));
        assertThrows(InvalidBondException.class, () -> m.priceForQuantity(null));
        assertThrows(InvalidBondException.class, () -> m.priceForQuantity(bd("0")));
        assertThrows(InvalidBondException.class, () -> m.priceForQuantity(bd("-3")));
    }
}
