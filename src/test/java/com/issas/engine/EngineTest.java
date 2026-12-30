package com.issas.engine;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Hand-computed checks of the calculation engine. The data below exists only in these tests. */
class EngineTest {
    private static Evaluation eval(Map<String, Double> raw) { return Engine.evaluate(raw, null, new Factors(), null, 40, 30, 30); }
    private static Map<String, Double> map(Object... kv) {
        Map<String, Double> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], ((Number) kv[i + 1]).doubleValue());
        return m;
    }

    @Test void catalogHas24IndicatorsWithOriginalWeights() {
        assertEquals(24, Catalog.INDICATORS.size());
        assertEquals(3, Catalog.get("E4").weight);
        assertEquals(1, Catalog.get("S7").weight);
    }

    @Test void emptyDataGivesNoScoreInsteadOfZero() {
        Evaluation ev = eval(new HashMap<>());
        assertEquals(0, ev.evaluated);
        assertEquals(0.0, ev.coverage);
        assertNull(ev.get("S1").score);
    }

    @Test void safetyIndicator() {
        // LTIFR = 6 x 1e6 / 400000 = 15 -> (30-15)/(30-5) = 60 ; severity 0.05 -> 100 ; fatalities 0 -> 100 ; committee -> 100
        Evaluation ev = eval(map("hours_worked", 400000, "accidents_lost_time", 6, "days_lost", 20, "fatalities", 0, "ohs_committee", 1));
        assertEquals(15.0, ev.info.get("ltifr"), 1e-9);
        assertEquals(84.0, ev.get("S1").score, 1e-9);   // (2*60 + 100 + 100 + 100) / 5
    }

    @Test void emissionsFromConsumption() {
        Evaluation ev = eval(map("diesel_l", 1000, "electricity_kwh", 10000, "turnover_kdt", 1000));
        assertEquals(2.68, ev.info.get("scope1_t"), 1e-9);
        assertEquals(4.68, ev.info.get("scope2_t"), 1e-9);
        assertEquals(7.36, ev.info.get("ghg_total_t"), 1e-9);
        assertEquals(0.00736, ev.info.get("ghg_intensity"), 1e-12);
    }

    @Test void declaredCo2OverridesComputation() {
        Evaluation ev = eval(map("diesel_l", 1000, "co2_declared_t", 50));
        assertEquals(50.0, ev.info.get("ghg_total_t"), 1e-9);
    }

    @Test void trendUsesPreviousCycle() {
        Map<String, Double> prev = map("electricity_kwh", 100000, "turnover_kdt", 100);
        Map<String, Double> cur = map("electricity_kwh", 97000, "turnover_kdt", 100, "energy_target", 1);
        Evaluation ev = Engine.evaluate(cur, prev, new Factors(), null, 40, 30, 30);
        ComponentResult c = ev.get("E4").components.get(1);
        assertEquals(-3.0, c.value, 1e-9);
        assertEquals(100.0, c.score, 1e-9);
    }

    @Test void impossibleValuesAreReportedNotScored() {
        Evaluation ev = eval(map("electricity_kwh", 1000, "renewable_kwh", 2000));
        assertFalse(ev.warnings.isEmpty());
        assertNull(ev.get("E4").components.get(0).score);
    }

    @Test void notApplicableComponentIsExcluded() {
        // no hazardous waste: only recycling counts. 30/60 -> 50
        Evaluation ev = eval(map("waste_total_t", 100, "waste_recycled_t", 30, "waste_hazardous_t", 0));
        assertEquals(50.0, ev.get("E6").score, 1e-9);
        assertEquals(100.0, ev.get("E6").coverage, 1e-9);
    }

    @Test void indicatorWithTooLittleDataIsNotEvaluated() {
        // E3: only the register (weight 1 of 3) is known -> 33 % < 50 %
        Evaluation ev = eval(map("legal_register", 1));
        assertNull(ev.get("E3").score);
        assertEquals(33.3, ev.get("E3").coverage, 0.1);
    }

    @Test void overallRenormalisesOnPillarsWithData() {
        Evaluation ev = eval(map("emergency_plan", 1, "emergency_drill", 1, "spill_kits", 1,
                "esg_oversight", 1, "esg_charter", 1, "esg_meetings", 4));
        assertEquals(100.0, ev.e, 1e-9);
        assertEquals(100.0, ev.g, 1e-9);
        assertEquals(0.0, ev.s, 1e-9);
        assertEquals(100.0, ev.overall, 1e-9);      // social has no data: not counted as 0
    }

    @Test void scoreFunctions() {
        assertEquals(0.0, Engine.score(Kind.HIGHER, -5, 0, 30));
        assertEquals(50.0, Engine.score(Kind.HIGHER, 15, 0, 30));
        assertEquals(100.0, Engine.score(Kind.HIGHER, 99, 0, 30));
        assertEquals(100.0, Engine.score(Kind.LOWER, -10, 30, 5));
        assertEquals(0.0, Engine.score(Kind.LOWER, 40, 30, 5));
    }
}
