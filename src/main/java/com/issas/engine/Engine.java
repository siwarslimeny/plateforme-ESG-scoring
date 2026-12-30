package com.issas.engine;

import java.util.*;

/**
 * Deterministic ESG calculation engine (no AI): raw data -> metrics -> indicator scores (0-100) -> pillar scores ->
 * overall score. Missing data is never replaced by a guess: an unmeasured component is left out and lowers the
 * "coverage" (reliability) of the result instead of counting as 0.
 *
 * Rules:
 *  - Component score: CHECK yes=100/no=0; HIGHER = clamp((v-worst)/(target-worst)); LOWER = clamp((worst-v)/(worst-target)).
 *  - Indicator score: weighted mean of its evaluated components; evaluated only if at least 50 % of the applicable
 *    component weight has data. Components "not applicable" (e.g. no hazardous waste) are excluded.
 *  - Pillar score: mean of its evaluated indicators weighted by the indicator weight (1-3).
 *  - Overall: pillar scores weighted E/S/G (40/30/30 by default), renormalised over the pillars that have data.
 */
public final class Engine {
    public static final double MIN_INDICATOR_COVERAGE = 50;
    private Engine() {}

    public static Evaluation evaluate(Map<String, Double> raw, Map<String, Double> prevRaw, Factors f,
                                      Map<String, double[]> overrides, int wE, int wS, int wG) {
        Evaluation ev = new Evaluation();
        Map<String, Double> m = metrics(raw, f, ev.warnings);
        Map<String, Double> pm = prevRaw == null ? Map.of() : metrics(prevRaw, f, new ArrayList<>());
        change(m, pm, "energy_intensity", "energy_intensity_change");
        change(m, pm, "water_intensity", "water_intensity_change");
        change(m, pm, "ghg_intensity", "ghg_intensity_change");

        double[] sum = new double[3], wsum = new double[3], aw = new double[3];
        for (Indicator in : Catalog.INDICATORS) {
            IndicatorResult r = indicator(in, m, overrides);
            ev.indicators.add(r);
            int p = idx(in.pillar);
            if (r.notApplicable) continue;
            aw[p] += in.weight; ev.applicable++;
            if (r.isEvaluated()) { sum[p] += in.weight * r.score; wsum[p] += in.weight; ev.evaluated++; }
        }
        double[] ps = new double[3];
        for (int i = 0; i < 3; i++) ps[i] = wsum[i] == 0 ? 0 : r1(sum[i] / wsum[i]);
        ev.e = ps[0]; ev.s = ps[1]; ev.g = ps[2];
        double[] w = {wE, wS, wG};
        double num = 0, den = 0;
        for (int i = 0; i < 3; i++) if (wsum[i] > 0) { num += ps[i] * w[i]; den += w[i]; }
        ev.overall = den == 0 ? 0 : r1(num / den);
        double tot = aw[0] + aw[1] + aw[2], done = wsum[0] + wsum[1] + wsum[2];
        ev.coverage = tot == 0 ? 0 : r1(done * 100 / tot);
        for (String k : INFO) { Double v = m.get(k); if (v != null && !v.isNaN()) ev.info.put(k, v); }
        return ev;
    }

    /** Re-aggregates pillar and overall scores from per-indicator scores (null = not evaluated): used for what-if projections. */
    public static double[] aggregate(Map<String, Double> indicatorScores, int wE, int wS, int wG) {
        double[] sum = new double[3], ws = new double[3];
        for (Indicator in : Catalog.INDICATORS) {
            Double v = indicatorScores.get(in.code);
            if (v == null) continue;
            int p = idx(in.pillar);
            sum[p] += in.weight * v; ws[p] += in.weight;
        }
        double[] w = {wE, wS, wG}, out = new double[4];
        double num = 0, den = 0;
        for (int i = 0; i < 3; i++) { out[i] = ws[i] == 0 ? 0 : r1(sum[i] / ws[i]); if (ws[i] > 0) { num += out[i] * w[i]; den += w[i]; } }
        out[3] = den == 0 ? 0 : r1(num / den);
        return out;
    }

    static final String[] INFO = {"energy_kwh", "energy_intensity", "scope1_t", "scope2_t", "ghg_total_t", "ghg_intensity",
            "ghg_per_employee", "ghg_per_vehicle", "fleet_l100", "water_intensity", "recycling_rate", "ltifr", "severity_rate"};

    private static IndicatorResult indicator(Indicator in, Map<String, Double> m, Map<String, double[]> ov) {
        List<ComponentResult> out = new ArrayList<>();
        double total = 0, done = 0, sum = 0;
        for (Component c : in.components) {
            double[] t = ov == null ? null : ov.get(in.code + "." + c.id);
            double worst = t == null ? c.worst : t[0], target = t == null ? c.target : t[1];
            Double v = m.get(c.metric);
            ComponentResult cr;
            if (v == null) cr = new ComponentResult(c, null, null, false, worst, target);
            else if (v.isNaN()) cr = new ComponentResult(c, null, null, true, worst, target);
            else cr = new ComponentResult(c, v, score(c.kind, v, worst, target), false, worst, target);
            out.add(cr);
            if (cr.notApplicable) continue;
            total += c.weight;
            if (cr.isEvaluated()) { done += c.weight; sum += c.weight * cr.score; }
        }
        if (total == 0) return new IndicatorResult(in, out, null, 0, true);
        double cov = r1(done * 100 / total);
        Double s = cov >= MIN_INDICATOR_COVERAGE && done > 0 ? Double.valueOf(r1(sum / done)) : null;
        return new IndicatorResult(in, out, s, cov, false);
    }

    /** Score of one value, 0-100. */
    public static double score(Kind k, double v, double worst, double target) {
        double s;
        if (k == Kind.CHECK) s = v >= 0.5 ? 1 : 0;
        else if (k == Kind.HIGHER) s = target == worst ? (v >= target ? 1 : 0) : (v - worst) / (target - worst);
        else s = target == worst ? (v <= target ? 1 : 0) : (worst - v) / (worst - target);
        return r1(Math.max(0, Math.min(1, s)) * 100);
    }

    // ---------------------------------------------------------------- metrics
    /** Derived metrics from the raw data. Absent = missing data; NaN = not applicable. */
    static Map<String, Double> metrics(Map<String, Double> raw, Factors f, List<String[]> warnings) {
        Map<String, Double> m = new HashMap<>(raw);
        Double turn = pos(raw.get("turnover_kdt")), emp = pos(raw.get("employees_total"));

        // consistency checks: an impossible pair of values invalidates the related metric (and is reported)
        Set<String> drop = new HashSet<>();
        rule(raw, warnings, drop, "renewable_kwh", "electricity_kwh", "renewable_share");
        rule(raw, warnings, drop, "water_recycled_m3", "water_m3", "water_recycled_share");
        rule(raw, warnings, drop, "waste_recycled_t", "waste_total_t", "recycling_rate");
        rule(raw, warnings, drop, "waste_hazardous_authorized_t", "waste_hazardous_t", "haz_authorized_share");
        rule(raw, warnings, drop, "sites_with_register", "sites_total", "sites_register_share");
        rule(raw, warnings, drop, "vehicles_low_emission", "vehicles_total", "low_emission_share");
        rule(raw, warnings, drop, "women", "employees_total", "women_share");
        rule(raw, warnings, drop, "contracts_written", "employees_total", "written_contract_share");
        rule(raw, warnings, drop, "below_min_wage", "employees_total", "below_min_wage_share");
        rule(raw, warnings, drop, "excess_hours", "employees_total", "excess_hours_share");
        rule(raw, warnings, drop, "disabled", "employees_total", "disabled_share");
        rule(raw, warnings, drop, "employees_trained", "employees_total", "trained_share");
        rule(raw, warnings, drop, "grievances_resolved", "grievances_received", "grievance_resolution");
        rule(raw, warnings, drop, "suppliers_screened", "suppliers_total", "screened_share");
        rule(raw, warnings, drop, "critical_audited", "critical_suppliers", "critical_audited_share");
        rule(raw, warnings, drop, "managers_trained", "managers_total", "managers_trained_share");
        rule(raw, warnings, drop, "esg_risks_mitigated", "esg_risks_identified", "mitigated_share");
        rule(raw, warnings, drop, "board_independent", "board_members", "independent_share");
        rule(raw, warnings, drop, "board_women", "board_members", "board_women_share");
        rule(raw, warnings, drop, "whistle_investigated", "whistle_received", "whistle_investigated_share");
        rule(raw, warnings, drop, "purchases_esg_kdt", "purchases_total_kdt", "esg_spend_share");

        // ---- environment
        Double elec = raw.get("electricity_kwh"), gas = raw.get("gas_m3"), dsl = raw.get("diesel_l"), gso = raw.get("gasoline_l"), lpg = raw.get("lpg_l");
        Double energy = sum(elec, times(gas, f.kwhGas), times(dsl, f.kwhDiesel), times(gso, f.kwhGasoline), times(lpg, f.kwhLpg));
        put(m, "energy_kwh", energy);
        put(m, "energy_intensity", div(energy, turn, 1));
        put(m, "renewable_share", ratio(raw, "renewable_kwh", "electricity_kwh", false));
        put(m, "sites_register_share", ratio(raw, "sites_with_register", "sites_total", false));
        put(m, "water_intensity", div(raw.get("water_m3"), turn, 1));
        put(m, "water_recycled_share", ratio(raw, "water_recycled_m3", "water_m3", false));
        put(m, "recycling_rate", ratio(raw, "waste_recycled_t", "waste_total_t", false));
        put(m, "haz_authorized_share", ratio(raw, "waste_hazardous_authorized_t", "waste_hazardous_t", true));
        Double s1 = sum(times(dsl, f.efDiesel), times(gso, f.efGasoline), times(lpg, f.efLpg), times(gas, f.efGas));
        if (s1 != null) s1 /= 1000;
        Double s2 = elec == null ? null : elec * f.efGrid / 1000;
        put(m, "scope1_t", s1);
        put(m, "scope2_t", s2);
        Double ghg = raw.get("co2_declared_t") != null ? raw.get("co2_declared_t") : sum(s1, s2);
        put(m, "ghg_total_t", ghg);
        put(m, "ghg_intensity", div(ghg, turn, 1));
        put(m, "ghg_per_employee", div(ghg, emp, 1));
        put(m, "ghg_per_vehicle", div(ghg, pos(raw.get("vehicles_total")), 1));
        put(m, "low_emission_share", ratio(raw, "vehicles_low_emission", "vehicles_total", false));
        Double fuel = sum(dsl, gso, lpg);
        put(m, "fleet_l100", div(fuel, pos(raw.get("fleet_km")), 100));

        // ---- social
        Double hrs = pos(raw.get("hours_worked"));
        put(m, "ltifr", div(raw.get("accidents_lost_time"), hrs, 1_000_000));
        put(m, "severity_rate", div(raw.get("days_lost"), hrs, 1000));
        put(m, "written_contract_share", ratio(raw, "contracts_written", "employees_total", false));
        put(m, "below_min_wage_share", ratio(raw, "below_min_wage", "employees_total", false));
        put(m, "excess_hours_share", ratio(raw, "excess_hours", "employees_total", false));
        put(m, "training_hours_per_employee", div(raw.get("training_hours"), emp, 1));
        put(m, "trained_share", ratio(raw, "employees_trained", "employees_total", false));
        put(m, "women_share", ratio(raw, "women", "employees_total", false));
        Double sm = pos(raw.get("avg_salary_men")), sw = raw.get("avg_salary_women");
        put(m, "pay_gap", sm == null || sw == null ? null : Math.abs(sm - sw) * 100 / sm);
        put(m, "disabled_share", ratio(raw, "disabled", "employees_total", false));
        Double com = raw.get("community_dt");
        put(m, "community_pct", com == null || turn == null ? null : com * 100 / (turn * 1000));
        Double recv = raw.get("grievances_received"), res = raw.get("grievances_resolved");
        put(m, "grievance_resolution", ratio(raw, "grievances_resolved", "grievances_received", true));
        if (recv != null && (recv == 0 || (res != null && res == 0))) m.put("grievance_days", Double.NaN);
        else if (raw.get("grievance_avg_days") != null && recv != null) m.put("grievance_days", raw.get("grievance_avg_days"));
        else m.remove("grievance_days");
        put(m, "screened_share", ratio(raw, "suppliers_screened", "suppliers_total", false));
        put(m, "critical_audited_share", ratio(raw, "critical_audited", "critical_suppliers", true));

        // ---- governance
        put(m, "managers_trained_share", ratio(raw, "managers_trained", "managers_total", false));
        put(m, "mitigated_share", ratio(raw, "esg_risks_mitigated", "esg_risks_identified", false));
        put(m, "independent_share", ratio(raw, "board_independent", "board_members", true));
        put(m, "board_women_share", ratio(raw, "board_women", "board_members", true));
        put(m, "whistle_investigated_share", ratio(raw, "whistle_investigated", "whistle_received", true));
        put(m, "esg_spend_share", ratio(raw, "purchases_esg_kdt", "purchases_total_kdt", false));
        for (String d : drop) m.remove(d);
        return m;
    }


    private static void rule(Map<String, Double> raw, List<String[]> w, Set<String> drop, String small, String big, String metric) {
        Double a = raw.get(small), b = raw.get(big);
        if (a != null && b != null && a > b) { w.add(new String[]{"gt", small, big}); drop.add(metric); }
    }

    private static void change(Map<String, Double> cur, Map<String, Double> prev, String base, String out) {
        Double c = cur.get(base), p = prev.get(base);
        if (c != null && p != null && !c.isNaN() && !p.isNaN() && p > 0) cur.put(out, (c / p - 1) * 100);
    }

    private static void put(Map<String, Double> m, String k, Double v) { if (v == null) m.remove(k); else m.put(k, v); }
    private static Double pos(Double v) { return v != null && v > 0 ? v : null; }
    private static Double times(Double v, double k) { return v == null ? null : v * k; }
    private static Double sum(Double... v) {
        double s = 0; boolean any = false;
        for (Double d : v) if (d != null) { s += d; any = true; }
        return any ? s : null;
    }
    private static Double div(Double a, Double b, double mult) { return a == null || b == null || b <= 0 ? null : a * mult / b; }

    /** small/big*100. When {@code naIfZero} and big == 0 the metric is not applicable (NaN); otherwise it is missing. */
    private static Double ratio(Map<String, Double> raw, String small, String big, boolean naIfZero) {
        Double a = raw.get(small), b = raw.get(big);
        if (b == null) return null;
        if (b == 0) return naIfZero ? Double.NaN : null;
        return a == null ? null : a * 100 / b;
    }

    private static int idx(String p) { return "E".equals(p) ? 0 : "S".equals(p) ? 1 : 2; }
    public static double r1(double v) { return Math.round(v * 10) / 10.0; }
}
