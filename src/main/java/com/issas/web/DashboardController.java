package com.issas.web;

import com.issas.model.*;
import com.issas.service.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Controller
public class DashboardController {
    private final DataStore db;
    private final ScoringService scoring;
    private final Selection sel;
    private final I18n i18n;

    public DashboardController(DataStore db, ScoringService scoring, Selection sel, I18n i18n) {
        this.db = db; this.scoring = scoring; this.sel = sel; this.i18n = i18n;
    }

    @GetMapping("/dashboard")
    public String dashboard(@RequestParam(required = false) Long campaign, Model m) {
        Campaign c = sel.campaign(campaign);
        m.addAttribute("campaign", c);
        m.addAttribute("campaigns", sel.openOrClosed());
        m.addAttribute("campaignLabel", i18n.campaignName(c));
        if (c == null) return "dashboard";
        Map<String, Object> charts = new LinkedHashMap<>();
        m.addAttribute("charts", charts);

        List<ScoreRow> rows = scoring.rows(c, null);
        List<ScoreRow> started = rows.stream().filter(r -> r.score.isStarted()).toList();
        double[] avg = scoring.averages(started);
        Campaign prev = db.previous(c);
        double[] pavg = prev == null ? new double[4] : scoring.averages(scoring.rows(prev, null));
        long completed = rows.stream().filter(r -> "Completed".equals(r.status)).count();
        m.addAttribute("kpiEntities", rows.size());
        m.addAttribute("kpiAvg", avg[3]);
        m.addAttribute("kpiDelta", prev == null || pavg[3] == 0 ? null : ScoringService.r1(avg[3] - pavg[3]));
        m.addAttribute("kpiCompleted", completed);
        m.addAttribute("kpiCompletion", rows.isEmpty() ? 0 : completed * 100 / rows.size());
        m.addAttribute("kpiEvidence", db.evidence.stream().filter(e -> e.campaignId.equals(c.id)).count());
        m.addAttribute("top", started.stream().limit(3).toList());
        List<ScoreRow> low = new ArrayList<>(started);
        Collections.reverse(low);
        m.addAttribute("low", low.stream().limit(3).toList());
        m.addAttribute("rows", rows);

        // computed reminders (nothing stored)
        List<Alert> alerts = new ArrayList<>();
        if ("Active".equals(c.status)) {
            try {
                long days = ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(c.endDate));
                if (days < 0) alerts.add(new Alert("risk", "overdue", i18n.campaignName(c), -days));
                else if (days <= 30) alerts.add(new Alert("warning", "deadline", i18n.campaignName(c), days));
            } catch (Exception ignored) { }
            for (ScoreRow r : rows) {
                if ("Completed".equals(r.status)) continue;
                alerts.add(new Alert("info", "incomplete", r.company.name, r.score.answered, r.score.total));
            }
        }
        for (ScoreRow r : rows) {
            if (!r.score.isStarted()) continue;
            Map<Long, Integer> ans = db.answers.get(db.key(c.id, r.company.id));
            long low2 = db.questions.stream().filter(q -> ans != null && ans.get(q.id) != null && ans.get(q.id) <= 1).count();
            if (low2 > 0) alerts.add(new Alert("warning", "lowCriteria", r.company.name, low2));
        }
        List<String> alertTypes = new ArrayList<>(), alertTexts = new ArrayList<>();
        for (Alert a : alerts.stream().limit(6).toList()) { alertTypes.add(a.type); alertTexts.add(i18n.alert(a)); }
        m.addAttribute("alertTypes", alertTypes);
        m.addAttribute("alertTexts", alertTexts);

        charts.put("pillars", List.of(avg[0], avg[1], avg[2]));
        charts.put("pillarsPrev", prev == null ? List.of() : List.of(pavg[0], pavg[1], pavg[2]));
        String[] tiers = {"Leader", "Advanced", "Progressing", "Developing", "Initial"};
        List<Long> counts = new ArrayList<>();
        for (String t : tiers) counts.add(started.stream().filter(r -> t.equals(r.score.rating)).count());
        charts.put("tierLabels", Arrays.stream(tiers).map(i18n::tier).toArray(String[]::new));
        charts.put("tierCounts", counts);
        List<String> tl = new ArrayList<>();
        List<Double> tv = new ArrayList<>();
        for (Campaign x : db.campaigns) {
            double[] a = scoring.averages(scoring.rows(x, null));
            if (a[3] > 0) { tl.add(i18n.campaignName(x)); tv.add(a[3]); }
        }
        charts.put("trendLabels", tl);
        charts.put("trendValues", tv);
        List<String> names = new ArrayList<>();
        List<Double> vals = new ArrayList<>();
        for (ScoreRow r : started) { names.add(r.company.name); vals.add(r.score.overall); }
        charts.put("entityLabels", names);
        charts.put("entityValues", vals);
        return "dashboard";
    }
}
