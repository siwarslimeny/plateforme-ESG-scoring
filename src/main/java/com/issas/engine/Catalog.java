package com.issas.engine;

import java.util.*;

/**
 * The 24 ESG indicators (same codes, pillars, weights and ISO references as the original criteria), each defined by
 * the raw data to collect, the formulas (see {@link Engine}) and the reference thresholds (worst -> 0, target -> 100).
 *
 * Thresholds are ISSAS reference values chosen as transparent, editable defaults (Settings page). They are NOT
 * regulatory limits: adjust them to your sector and validate them with your own policy.
 * Unit "yn" = yes/no fact.
 */
public final class Catalog {
    private Catalog() {}

    /** Cross-cutting data used by several indicators (group "GEN"). */
    public static final List<FieldDef> GENERAL = List.of(
            new FieldDef("turnover_kdt", "GEN", "kDT", false),
            new FieldDef("employees_total", "GEN", "n", false));

    public static final List<Indicator> INDICATORS;
    private static final Map<String, Indicator> BY_CODE = new HashMap<>();

    static {
        List<Indicator> l = new ArrayList<>();
        // ---------------- ENVIRONMENT ----------------
        l.add(ind("E1", "E", 2, "ISO 14001 §5.2",
                f("env_policy_documented:yn", "env_policy_communicated:yn", "env_policy_reviewed:yn"),
                chk("documented", "env_policy_documented", 1), chk("communicated", "env_policy_communicated", 1), chk("reviewed", "env_policy_reviewed", 1)));
        l.add(ind("E2", "E", 3, "ISO 14001 §6.1.2",
                f("sites_total:n", "sites_with_register:n"),
                hi("register", "sites_register_share", 0, 100, 1, "%")));
        l.add(ind("E3", "E", 3, "ISO 14001 §6.1.3 / §9.1.2",
                f("legal_register:yn", "env_infractions:n"),
                chk("register", "legal_register", 1), lo("infractions", "env_infractions", 0, 3, 2, "n")));
        l.add(ind("E4", "E", 3, "ISO 14001 §6.2",
                f("electricity_kwh:kWh", "renewable_kwh:kWh", "gas_m3:m3", "diesel_l:L", "gasoline_l:L", "lpg_l:L", "energy_target:yn"),
                hi("renewable", "renewable_share", 0, 30, 1, "%"), lo("intensity", "energy_intensity_change", -3, 5, 2, "%"),
                chk("target", "energy_target", 1)));
        l.add(ind("E5", "E", 2, "ISO 14001 §8.1",
                f("water_m3:m3", "water_recycled_m3:m3", "water_metering:yn"),
                lo("intensity", "water_intensity_change", -3, 5, 2, "%"), hi("recycled", "water_recycled_share", 0, 25, 1, "%"),
                chk("metering", "water_metering", 1)));
        l.add(ind("E6", "E", 2, "ISO 14001 §8.1",
                f("waste_total_t:t", "waste_recycled_t:t", "waste_hazardous_t:t", "waste_hazardous_authorized_t:t"),
                hi("recycling", "recycling_rate", 0, 60, 1, "%"), hi("hazardous", "haz_authorized_share", 0, 100, 2, "%")));
        l.add(ind("E7", "E", 3, "ISO 14001 §9.1",
                f("vehicles_total:n", "vehicles_low_emission:n", "fleet_km:km", "co2_declared_t:tCO2e", "ghg_inventory:yn"),
                lo("intensity", "ghg_intensity_change", -3, 5, 2, "%"), hi("fleet", "low_emission_share", 0, 20, 1, "%"),
                chk("inventory", "ghg_inventory", 1)));
        l.add(ind("E8", "E", 1, "ISO 14001 §8.2",
                f("emergency_plan:yn", "emergency_drill:yn", "spill_kits:yn"),
                chk("plan", "emergency_plan", 1), chk("drill", "emergency_drill", 1), chk("kits", "spill_kits", 1)));
        // ---------------- SOCIAL ----------------
        l.add(ind("S1", "S", 3, "ISO 26000 §6.4.6",
                f("hours_worked:h", "accidents_lost_time:n", "days_lost:d", "fatalities:n", "ohs_committee:yn"),
                lo("ltifr", "ltifr", 5, 30, 2, "n"), lo("severity", "severity_rate", 0.5, 3, 1, "n"),
                lo("fatalities", "fatalities", 0, 1, 1, "n"), chk("committee", "ohs_committee", 1)));
        l.add(ind("S2", "S", 2, "ISO 26000 §6.4 / §6.3.7",
                f("contracts_written:n", "below_min_wage:n", "excess_hours:n", "hr_policy:yn"),
                hi("contracts", "written_contract_share", 50, 100, 1, "%"), lo("minwage", "below_min_wage_share", 0, 5, 2, "%"),
                lo("hours", "excess_hours_share", 0, 10, 1, "%"), chk("policy", "hr_policy", 1)));
        l.add(ind("S3", "S", 2, "ISO 26000 §6.4.7",
                f("training_hours:h", "employees_trained:n"),
                hi("hours", "training_hours_per_employee", 0, 20, 1, "h"), hi("trained", "trained_share", 0, 80, 1, "%")));
        l.add(ind("S4", "S", 2, "ISO 26000 §6.3.7",
                f("women:n", "avg_salary_men:DT", "avg_salary_women:DT", "disabled:n"),
                hi("women", "women_share", 0, 40, 1, "%"), lo("paygap", "pay_gap", 5, 25, 1, "%"),
                hi("disabled", "disabled_share", 0, 1, 1, "%")));
        l.add(ind("S5", "S", 1, "ISO 26000 §6.8",
                f("community_dt:DT", "community_plan:yn"),
                hi("investment", "community_pct", 0, 1, 1, "%"), chk("plan", "community_plan", 1)));
        l.add(ind("S6", "S", 2, "ISO 26000 §6.7",
                f("data_breaches:n", "product_safety_incidents:n", "data_policy:yn", "product_checks:yn"),
                lo("breaches", "data_breaches", 0, 3, 1, "n"), lo("incidents", "product_safety_incidents", 0, 3, 1, "n"),
                chk("dpolicy", "data_policy", 1), chk("pchecks", "product_checks", 1)));
        l.add(ind("S7", "S", 1, "ISO 26000 §6.3.6",
                f("grievance_channel:yn", "grievances_received:n", "grievances_resolved:n", "grievance_avg_days:d"),
                chk("channel", "grievance_channel", 1), hi("resolution", "grievance_resolution", 0, 90, 1, "%"),
                lo("delay", "grievance_days", 15, 60, 1, "d")));
        l.add(ind("S8", "S", 2, "ISO 26000 §6.6.6",
                f("suppliers_total:n", "suppliers_screened:n", "critical_suppliers:n", "critical_audited:n", "supplier_code:yn"),
                hi("screened", "screened_share", 0, 80, 1, "%"), hi("audited", "critical_audited_share", 0, 50, 1, "%"),
                chk("code", "supplier_code", 1)));
        // ---------------- GOVERNANCE ----------------
        l.add(ind("G1", "G", 3, "ISO 26000 §6.2",
                f("esg_oversight:yn", "esg_charter:yn", "esg_meetings:n"),
                chk("oversight", "esg_oversight", 1), chk("charter", "esg_charter", 1), hi("meetings", "esg_meetings", 0, 4, 1, "n")));
        l.add(ind("G2", "G", 3, "ISO 26000 §6.6.3",
                f("code_ethics:yn", "anticorruption_policy:yn", "managers_total:n", "managers_trained:n", "corruption_cases:n"),
                chk("code", "code_ethics", 1), chk("policy", "anticorruption_policy", 1),
                hi("training", "managers_trained_share", 0, 100, 1, "%"), lo("cases", "corruption_cases", 0, 1, 2, "n")));
        l.add(ind("G3", "G", 2, "ISO 26000 §7.5",
                f("report_published:yn", "report_framework:yn", "report_assured:yn"),
                chk("published", "report_published", 1), chk("framework", "report_framework", 1), chk("assured", "report_assured", 1)));
        l.add(ind("G4", "G", 2, "ISO 26000 §6.2",
                f("risk_register_esg:yn", "esg_risks_identified:n", "esg_risks_mitigated:n", "risk_reviews:n"),
                chk("register", "risk_register_esg", 1), hi("mitigated", "mitigated_share", 0, 100, 1, "%"),
                hi("reviews", "risk_reviews", 0, 2, 1, "n")));
        l.add(ind("G5", "G", 1, "ISO 26000 §6.2",
                f("board_members:n", "board_independent:n", "board_women:n"),
                hi("independent", "independent_share", 0, 33, 1, "%"), hi("women", "board_women_share", 0, 30, 1, "%")));
        l.add(ind("G6", "G", 2, "ISO 26000 §6.6.3",
                f("whistle_channel:yn", "whistle_protection:yn", "whistle_received:n", "whistle_investigated:n"),
                chk("channel", "whistle_channel", 1), chk("protection", "whistle_protection", 1),
                hi("investigated", "whistle_investigated_share", 0, 100, 1, "%")));
        l.add(ind("G7", "G", 1, "ISO 26000 §6.6.6",
                f("procurement_policy:yn", "purchases_total_kdt:kDT", "purchases_esg_kdt:kDT"),
                chk("policy", "procurement_policy", 1), hi("spend", "esg_spend_share", 0, 50, 1, "%")));
        l.add(ind("G8", "G", 2, "ISO 26000 §7.7",
                f("mgmt_reviews:n", "esg_kpis:yn", "review_actions:yn"),
                hi("reviews", "mgmt_reviews", 0, 4, 1, "n"), chk("kpis", "esg_kpis", 1), chk("actions", "review_actions", 1)));
        INDICATORS = Collections.unmodifiableList(l);
        for (Indicator i : l) BY_CODE.put(i.code, i);
    }

    public static Indicator get(String code) { return BY_CODE.get(code); }

    /** All raw fields (general + every indicator). */
    public static List<FieldDef> allFields() {
        List<FieldDef> out = new ArrayList<>(GENERAL);
        for (Indicator i : INDICATORS) out.addAll(i.fields);
        return out;
    }

    public static FieldDef field(String key) {
        for (FieldDef d : allFields()) if (d.key.equals(key)) return d;
        return null;
    }

    // ---- tiny builders ----
    private static Indicator ind(String code, String pillar, int w, String ref, List<FieldDef> fields, Component... comps) {
        List<FieldDef> fs = new ArrayList<>();
        for (FieldDef d : fields) fs.add(new FieldDef(d.key, code, d.unit, d.yesNo));
        return new Indicator(code, pillar, w, ref, List.of(comps), List.copyOf(fs));
    }

    private static List<FieldDef> f(String... specs) {
        List<FieldDef> out = new ArrayList<>();
        for (String s : specs) {
            String[] p = s.split(":");
            out.add(new FieldDef(p[0], "", p[1], p[1].equals("yn")));
        }
        return out;
    }

    private static Component chk(String id, String field, int w) { return new Component(id, Kind.CHECK, field, 0, 1, w, ""); }
    private static Component hi(String id, String metric, double worst, double target, int w, String unit) { return new Component(id, Kind.HIGHER, metric, worst, target, w, unit); }
    private static Component lo(String id, String metric, double target, double worst, int w, String unit) { return new Component(id, Kind.LOWER, metric, worst, target, w, unit); }
}
