package com.issas.service;

import com.issas.model.*;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Rule-based analysis engine (no machine learning). It turns the self-assessment answers, the documents
 * attached and the other entities' scores into insights and a prioritised action plan, written in the
 * viewer's language. It is isolated behind this service so a statistical model or an LLM could replace it.
 */
@Service
public class AnalysisService {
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
        public int level, potential;
    }

    public static class Analysis {
        public boolean available;
        public String headline;
        public Score current, projected;
        public int confidence;
        public List<Insight> insights = new ArrayList<>();
        public List<Rec> recs = new ArrayList<>();
    }

    public Analysis generate(Long campaignId, Long companyId) {
        Analysis a = new Analysis();
        Map<Long, Integer> ans = db.answers.get(db.key(campaignId, companyId));
        if (ans == null || ans.isEmpty()) return a;
        a.available = true;
        a.current = scoring.score(ans);

        List<Rec> gaps = new ArrayList<>();
        for (Question q : db.questions) {
            Integer lv = ans.get(q.id);
            if (lv == null || lv > 2) continue;
            Rec r = new Rec();
            r.code = q.code; r.pillar = q.pillar; r.ref = q.ref; r.level = lv;
            r.title = i18n.qAction(q);
            r.rationale = i18n.msg("plan.rec.rationale", i18n.qText(q), lv);
            r.potential = q.weight * (4 - lv);
            r.priority = r.potential >= 8 ? "High" : r.potential >= 4 ? "Medium" : "Low";
            r.effort = lv == 0 ? "High" : lv == 1 ? "Medium" : "Low";
            r.impact = q.weight >= 3 ? "High" : q.weight == 2 ? "Medium" : "Low";
            r.timeline = r.effort.equals("Low") ? "short" : r.effort.equals("Medium") ? "mid" : "long";
            ActionItem it = db.actions.get(db.key(campaignId, companyId) + ":" + q.code);
            if (it != null) { r.status = it.status; r.owner = it.owner; r.due = it.due; }
            gaps.add(r);
        }
        gaps.sort((x, y) -> Integer.compare(y.potential, x.potential));
        a.recs = new ArrayList<>(gaps.subList(0, Math.min(8, gaps.size())));

        Map<Long, Integer> improved = new HashMap<>(ans);
        for (Rec r : a.recs.subList(0, Math.min(5, a.recs.size()))) {
            for (Question q : db.questions) if (q.code.equals(r.code)) improved.put(q.id, Math.max(ans.get(q.id), 3));
        }
        a.projected = scoring.score(improved);

        Score s = a.current;
        String strong = s.e >= s.s && s.e >= s.g ? "E" : s.s >= s.g ? "S" : "G";
        String weak = s.e <= s.s && s.e <= s.g ? "E" : s.s <= s.g ? "S" : "G";
        a.headline = i18n.msg("plan.headline", s.overall, i18n.tier(s.rating), i18n.pillar(strong), i18n.pillar(weak));
        a.insights.add(new Insight("positive", i18n.msg("plan.in.lead.title", i18n.pillar(strong)), i18n.msg("plan.in.lead.text")));
        a.insights.add(new Insight("warning", i18n.msg("plan.in.weak.title", i18n.pillar(weak)), i18n.msg("plan.in.weak.text")));

        Campaign c = db.campaign(campaignId);
        Double prev = c == null ? null : scoring.prevOverall(companyId, c);
        if (prev != null) {
            double d = ScoringService.r1(s.overall - prev);
            a.insights.add(new Insight(d >= 0 ? "positive" : "risk", i18n.msg("plan.in.trend.title"),
                    i18n.msg(d >= 0 ? "plan.in.trend.up" : "plan.in.trend.down", Math.abs(d), prev)));
        }
        if (c != null) {
            double[] avg = scoring.averages(scoring.rows(c, null));
            if (avg[3] > 0) {
                double d = ScoringService.r1(s.overall - avg[3]);
                a.insights.add(new Insight(d >= 0 ? "info" : "warning", i18n.msg("plan.in.bench.title"),
                        i18n.msg(d >= 0 ? "plan.in.bench.above" : "plan.in.bench.below", avg[3], Math.abs(d))));
            }
        }
        double evid = evidenceCoverage(campaignId, companyId, ans);
        long withDoc = Math.round(evid * ans.size());
        if (withDoc == 0) a.insights.add(new Insight("risk", i18n.msg("plan.in.noevid.title"), i18n.msg("plan.in.noevid.text")));
        else a.insights.add(new Insight(evid >= 0.5 ? "positive" : "info", i18n.msg("plan.in.evid.title"), i18n.msg("plan.in.evid.text", withDoc, ans.size())));
        for (Question q : db.questions) {
            Integer lv = ans.get(q.id);
            if (lv != null && lv <= 1 && (q.code.equals("E3") || q.code.equals("G2") || q.code.equals("S1")))
                a.insights.add(new Insight("risk", i18n.msg("plan.in.risk.title", q.code), i18n.msg("plan.in.risk.text", i18n.qText(q), lv)));
        }
        double frac = (double) s.answered / Math.max(1, s.total);
        a.confidence = (int) Math.round(50 + 30 * frac + 20 * evid);
        return a;
    }

    /** Share of the answered criteria that have at least one document attached. */
    public double evidenceCoverage(Long campaignId, Long companyId, Map<Long, Integer> ans) {
        if (ans == null || ans.isEmpty()) return 0;
        Set<String> codes = new HashSet<>();
        for (Evidence e : db.evidence)
            if (e.campaignId.equals(campaignId) && e.companyId.equals(companyId) && e.questionCode != null && !e.questionCode.isBlank()) codes.add(e.questionCode);
        int n = 0;
        for (Question q : db.questions) if (ans.containsKey(q.id) && codes.contains(q.code)) n++;
        return (double) n / ans.size();
    }
}
