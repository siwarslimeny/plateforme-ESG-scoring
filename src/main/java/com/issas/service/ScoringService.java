package com.issas.service;

import com.issas.engine.*;
import com.issas.model.*;
import org.springframework.stereotype.Service;

import java.util.*;

/** Runs the calculation engine on the collected data and builds the scores shown in the pages. */
@Service
public class ScoringService {
    /** Below this data coverage the score is shown as provisional ("Insufficient data") instead of a maturity level. */
    public static final double MIN_COVERAGE = 60;
    private final DataStore db;

    public ScoringService(DataStore db) { this.db = db; }

    /** Full evaluation (indicators, components, computed metrics, warnings) of one entity for one cycle. */
    public Evaluation evaluate(Long campaignId, Long companyId) {
        Map<String, Double> raw = new HashMap<>(db.data.getOrDefault(db.key(campaignId, companyId), Map.of()));
        Company co = db.company(companyId);
        if (!raw.isEmpty() && !raw.containsKey("employees_total") && co != null && co.employees > 0)
            raw.put("employees_total", (double) co.employees);      // headcount of the entity record, if not typed in the form
        Map<String, Double> prev = null;
        Campaign c = db.campaign(campaignId);
        if (c != null) {
            for (int i = db.campaigns.size() - 1; i >= 0; i--) {
                Campaign p = db.campaigns.get(i);
                if (p.id < c.id && db.hasData(p.id, companyId)) {
                    prev = new HashMap<>(db.data.get(db.key(p.id, companyId)));
                    if (!prev.containsKey("employees_total") && co != null && co.employees > 0) prev.put("employees_total", (double) co.employees);
                    break;
                }
            }
        }
        Settings w = db.settings;
        return Engine.evaluate(raw, prev, db.factors, db.thresholds, w.weightE, w.weightS, w.weightG);
    }

    public Score score(Long campaignId, Long companyId) { return toScore(evaluate(campaignId, companyId)); }

    public Score toScore(Evaluation ev) {
        Score s = new Score();
        s.e = ev.e; s.s = ev.s; s.g = ev.g; s.overall = ev.overall;
        s.answered = ev.evaluated; s.total = Catalog.INDICATORS.size(); s.coverage = ev.coverage;
        s.rating = !s.isStarted() ? "Initial" : ev.coverage < MIN_COVERAGE ? "Insufficient" : rating(ev.overall);
        return s;
    }

    public String rating(double v) {
        if (v >= 80) return "Leader";
        if (v >= 65) return "Advanced";
        if (v >= 50) return "Progressing";
        if (v >= 35) return "Developing";
        return "Initial";
    }

    public Double prevOverall(Long companyId, Campaign c) {
        for (int i = db.campaigns.size() - 1; i >= 0; i--) {
            Campaign p = db.campaigns.get(i);
            if (p.id < c.id && db.hasData(p.id, companyId)) {
                Score s = score(p.id, companyId);
                if (s.isStarted()) return s.overall;
            }
        }
        return null;
    }

    public Score latestScore(Long companyId) {
        for (int i = db.campaigns.size() - 1; i >= 0; i--) {
            Campaign p = db.campaigns.get(i);
            if (db.hasData(p.id, companyId)) return score(p.id, companyId);
        }
        return null;
    }

    public List<ScoreRow> rows(Campaign c, Collection<Long> only) {
        List<ScoreRow> out = new ArrayList<>();
        for (Company co : db.participants(c)) {
            if (only != null && !only.contains(co.id)) continue;
            out.add(new ScoreRow(co, score(c.id, co.id), prevOverall(co.id, c), db.statusOf(c.id, co.id)));
        }
        out.sort(Comparator.comparingDouble((ScoreRow r) -> r.score.overall).reversed());
        return out;
    }

    /** Average [E, S, G, overall] of the started rows. */
    public double[] averages(List<ScoreRow> rows) {
        double[] a = new double[4];
        int n = 0;
        for (ScoreRow r : rows) {
            if (!r.score.isStarted()) continue;
            a[0] += r.score.e; a[1] += r.score.s; a[2] += r.score.g; a[3] += r.score.overall; n++;
        }
        for (int i = 0; i < 4; i++) a[i] = n == 0 ? 0 : r1(a[i] / n);
        return a;
    }

    public Map<String, Object> history(Long companyId) {
        List<String> labels = new ArrayList<>();
        List<Double> values = new ArrayList<>();
        for (Campaign c : db.campaigns) {
            if (db.hasData(c.id, companyId)) {
                Score s = score(c.id, companyId);
                if (!s.isStarted()) continue;
                labels.add(c.name);
                values.add(s.overall);
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("labels", labels); m.put("values", values);
        return m;
    }

    public static double r1(double v) { return Math.round(v * 10) / 10.0; }
}
