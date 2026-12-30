package com.issas.service;

import com.issas.engine.*;
import com.issas.model.*;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Rule-based analysis (no machine learning, no external service): turns the computed indicators into insights and a
 * prioritised action plan. Every sentence is built from measured values and thresholds; nothing is estimated.
 */
@Service
public class AnalysisService {
    /** An indicator below this score gets a recommendation. */
    static final double GAP_BELOW = 70;
    /** What-if scenario: the top recommended indicators reach this score. */
    static final double SCENARIO_SCORE = 75;

    private final DataStore db;
    private final ScoringService scoring;
    private final I18n i18n;

    public AnalysisService(DataStore db, ScoringService scoring, I18n i18n) { this.db = db; this.scoring = scoring; this.i18n = i18n; }

    public static class Insight {
        public String type, title, text;
        public Insight(String type, String title, String text) { this.type = type; this.title = title; this.text = text; }
    }

    /** priority / effort / impact hold codes (High, Medium, Low); timeline holds short | mid | long. */
    public static class Rec {
        public String code, pillar, title, rationale, priority, effort, impact, ref, timeline, status = "Todo", owner = "", due = "";
        public double score, potential;
    }

    public static class Analysis {
        public boolean available;
        public String headline;
        public Score current, projected;
        /** Data coverage in %, shown as the reliability of the analysis. */
        public int confidence;
        public List<Insight> insights = new ArrayList<>();
        public List<Rec> recs = new ArrayList<>();
    }

    public Analysis generate(Long campaignId, Long companyId) {
        Analysis a = new Analysis();
        if (!db.hasData(campaignId, companyId)) return a;
        Evaluation ev = scoring.evaluate(campaignId, companyId);
        if (ev.evaluated == 0) return a;
        a.available = true;
        Score s = scoring.toScore(ev);
        a.current = s;
        a.confidence = (int) Math.round(ev.coverage);

        // gaps: evaluated indicators below the threshold, biggest potential first
        List<Rec> gaps = new ArrayList<>();
        for (IndicatorResult r : ev.indicators) {
            if (!r.isEvaluated() || r.score >= GAP_BELOW) continue;
            Indicator in = r.indicator;
            ComponentResult w = r.weakest();
            Rec x = new Rec();
            x.code = in.code; x.pillar = in.pillar; x.ref = in.ref; x.score = r.score;
            x.title = i18n.indAction(in.code);
            x.rationale = w == null ? "" : i18n.msg("plan.rec.rationale", i18n.indName(in), r.score,
                    i18n.comp(in.code, w.component.id), i18n.value(w), i18n.target(w));
            x.potential = ScoringService.r1(in.weight * (100 - r.score) / 100.0);
            x.priority = x.potential >= 1.8 ? "High" : x.potential >= 0.9 ? "Medium" : "Low";
            x.effort = w == null || w.component.kind == Kind.CHECK ? "Low" : w.score >= 25 ? "Medium" : "High";
            x.impact = in.weight >= 3 ? "High" : in.weight == 2 ? "Medium" : "Low";
            x.timeline = x.effort.equals("Low") ? "short" : x.effort.equals("Medium") ? "mid" : "long";
            ActionItem it = db.actions.get(db.key(campaignId, companyId) + ":" + in.code);
            if (it != null) { x.status = it.status; x.owner = it.owner; x.due = it.due; }
            gaps.add(x);
        }
        gaps.sort((x, y) -> Double.compare(y.potential, x.potential));
        a.recs = new ArrayList<>(gaps.subList(0, Math.min(8, gaps.size())));

        // scenario: the 5 first recommended indicators reach SCENARIO_SCORE
        Map<String, Double> sc = new HashMap<>();
        for (IndicatorResult r : ev.indicators) if (r.isEvaluated()) sc.put(r.indicator.code, r.score);
        for (Rec r : a.recs.subList(0, Math.min(5, a.recs.size()))) sc.put(r.code, Math.max(sc.get(r.code), SCENARIO_SCORE));
        double[] p = Engine.aggregate(sc, db.settings.weightE, db.settings.weightS, db.settings.weightG);
        Score proj = new Score();
        proj.e = p[0]; proj.s = p[1]; proj.g = p[2]; proj.overall = p[3]; proj.answered = s.answered; proj.total = s.total;
        proj.coverage = s.coverage; proj.rating = scoring.rating(p[3]);
        a.projected = proj;

        // insights
        String strong = s.e >= s.s && s.e >= s.g ? "E" : s.s >= s.g ? "S" : "G";
        String weak = s.e <= s.s && s.e <= s.g ? "E" : s.s <= s.g ? "S" : "G";
        a.headline = i18n.msg("plan.headline", s.overall, i18n.tier(s.rating), i18n.pillar(strong), i18n.pillar(weak), ScoringService.r1(ev.coverage));
        a.insights.add(new Insight(ev.coverage < ScoringService.MIN_COVERAGE ? "warning" : "info", i18n.msg("plan.in.cov.title"),
                i18n.msg("plan.in.cov.text", ev.evaluated, ev.applicable, ScoringService.r1(ev.coverage))));
        a.insights.add(new Insight("positive", i18n.msg("plan.in.lead.title", i18n.pillar(strong)), i18n.msg("plan.in.lead.text")));
        a.insights.add(new Insight("warning", i18n.msg("plan.in.weak.title", i18n.pillar(weak)), i18n.msg("plan.in.weak.text")));

        // critical facts, straight from the data
        critical(a, ev, "S1", "fatalities");
        critical(a, ev, "E3", "infractions");
        critical(a, ev, "G2", "cases");
        critical(a, ev, "S6", "breaches");

        List<String> missing = new ArrayList<>();
        for (IndicatorResult r : ev.indicators) if (r.isMissing()) missing.add(r.indicator.code);
        if (!missing.isEmpty()) a.insights.add(new Insight("info", i18n.msg("plan.in.missing.title", missing.size()),
                i18n.msg("plan.in.missing.text", String.join(", ", missing))));
        for (String[] w : ev.warnings) a.insights.add(new Insight("risk", i18n.msg("plan.in.warn.title"), i18n.warning(w)));

        Campaign c = db.campaign(campaignId);
        Double prev = c == null ? null : scoring.prevOverall(companyId, c);
        if (prev != null) {
            double d = ScoringService.r1(s.overall - prev);
            a.insights.add(new Insight(d >= 0 ? "positive" : "risk", i18n.msg("plan.in.trend.title"),
                    i18n.msg(d >= 0 ? "plan.in.trend.up" : "plan.in.trend.down", Math.abs(d), prev)));
        }
        if (c != null) {
            List<ScoreRow> all = scoring.rows(c, null);
            double[] avg = scoring.averages(all);
            // a benchmark only makes sense when at least one other entity has data
            if (all.stream().filter(r -> r.score.isStarted()).count() > 1 && avg[3] > 0) {
                double d = ScoringService.r1(s.overall - avg[3]);
                a.insights.add(new Insight(d >= 0 ? "info" : "warning", i18n.msg("plan.in.bench.title"),
                        i18n.msg(d >= 0 ? "plan.in.bench.above" : "plan.in.bench.below", avg[3], Math.abs(d))));
            }
        }
        Set<String> docs = documented(campaignId, companyId);
        long withDoc = ev.indicators.stream().filter(r -> r.isEvaluated() && docs.contains(r.indicator.code)).count();
        if (withDoc == 0) a.insights.add(new Insight("risk", i18n.msg("plan.in.noevid.title"), i18n.msg("plan.in.noevid.text")));
        else a.insights.add(new Insight(withDoc * 2 >= ev.evaluated ? "positive" : "info", i18n.msg("plan.in.evid.title"),
                i18n.msg("plan.in.evid.text", withDoc, ev.evaluated)));
        return a;
    }

    private void critical(Analysis a, Evaluation ev, String code, String compId) {
        IndicatorResult r = ev.get(code);
        if (r == null) return;
        for (ComponentResult c : r.components)
            if (c.component.id.equals(compId) && c.value != null && c.value > 0)
                a.insights.add(new Insight("risk", i18n.msg("plan.in.risk.title", code),
                        i18n.msg("plan.in.risk.text", i18n.comp(code, compId), i18n.value(c))));
    }

    /** Indicator codes that have at least one document attached for this cycle and entity. */
    public Set<String> documented(Long campaignId, Long companyId) {
        Set<String> codes = new HashSet<>();
        for (Evidence e : db.evidence)
            if (e.campaignId.equals(campaignId) && e.companyId.equals(companyId) && e.questionCode != null && !e.questionCode.isBlank()) codes.add(e.questionCode);
        return codes;
    }
}
