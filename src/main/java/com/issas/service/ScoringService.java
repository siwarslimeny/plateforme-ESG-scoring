package com.issas.service;

import com.issas.model.*;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class ScoringService {
    private final DataStore db;

    public ScoringService(DataStore db) { this.db = db; }

    public Score score(Long campaignId, Long companyId) {
        return score(db.answers.getOrDefault(db.key(campaignId, companyId), Map.of()));
    }

    public Score score(Map<Long, Integer> ans) {
        double[] sum = new double[3], max = new double[3];
        int answered = 0;
        for (Question q : db.questions) {
            int i = idx(q.pillar);
            max[i] += q.weight * 4.0;
            Integer a = ans.get(q.id);
            if (a != null) { sum[i] += q.weight * a; answered++; }
        }
        Score s = new Score();
        s.e = r1(max[0] == 0 ? 0 : sum[0] * 100 / max[0]);
        s.s = r1(max[1] == 0 ? 0 : sum[1] * 100 / max[1]);
        s.g = r1(max[2] == 0 ? 0 : sum[2] * 100 / max[2]);
        Settings w = db.settings;
        double tw = Math.max(1, w.weightE + w.weightS + w.weightG);
        s.overall = r1((s.e * w.weightE + s.s * w.weightS + s.g * w.weightG) / tw);
        s.answered = answered;
        s.total = db.questions.size();
        s.rating = rating(s.overall);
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
            if (p.id < c.id && db.answers.containsKey(db.key(p.id, companyId))) return score(p.id, companyId).overall;
        }
        return null;
    }

    public Score latestScore(Long companyId) {
        for (int i = db.campaigns.size() - 1; i >= 0; i--) {
            Campaign p = db.campaigns.get(i);
            if (db.answers.containsKey(db.key(p.id, companyId))) return score(p.id, companyId);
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
            if (db.answers.containsKey(db.key(c.id, companyId))) {
                labels.add(c.name);
                values.add(score(c.id, companyId).overall);
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("labels", labels); m.put("values", values);
        return m;
    }

    public List<QuestionResult> details(Long campaignId, Long companyId) {
        Map<Long, Integer> ans = db.answers.getOrDefault(db.key(campaignId, companyId), Map.of());
        List<QuestionResult> out = new ArrayList<>();
        for (Question q : db.questions) out.add(new QuestionResult(q, ans.get(q.id)));
        return out;
    }

    private static int idx(String p) { return "E".equals(p) ? 0 : "S".equals(p) ? 1 : 2; }
    public static double r1(double v) { return Math.round(v * 10) / 10.0; }
}
