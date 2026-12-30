package com.issas.web;

import com.issas.engine.*;
import com.issas.model.*;
import com.issas.service.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Controller
public class ResultsController {
    private final DataStore db;
    private final ScoringService scoring;
    private final Selection sel;
    private final I18n i18n;

    public ResultsController(DataStore db, ScoringService scoring, Selection sel, I18n i18n) {
        this.db = db; this.scoring = scoring; this.sel = sel; this.i18n = i18n;
    }

    @GetMapping("/results")
    public String results(@RequestParam(required = false) Long campaign, @RequestParam(required = false) Long company, Model m) {
        Campaign c = sel.campaign(campaign);
        m.addAttribute("campaigns", sel.openOrClosed());
        m.addAttribute("campaign", c);
        m.addAttribute("campaignLabel", i18n.campaignName(c));
        if (c == null) return "results";
        List<ScoreRow> rows = scoring.rows(c, null);
        m.addAttribute("rows", rows);
        double[] avg = scoring.averages(rows);
        m.addAttribute("avg", avg);
        Company co = sel.companyOrNull(company, c);
        m.addAttribute("company", co);
        Map<String, Object> ch = new LinkedHashMap<>();
        if (co != null) {
            Evaluation ev = scoring.evaluate(c.id, co.id);
            Score s = scoring.toScore(ev);
            m.addAttribute("score", s);
            m.addAttribute("ev", ev);
            m.addAttribute("status", db.statusOf(c.id, co.id));
            m.addAttribute("details", ev.indicators);
            m.addAttribute("info", ev.info);
            m.addAttribute("warnings", ev.warnings.stream().map(i18n::warning).toList());
            m.addAttribute("notes", db.notes.getOrDefault(db.key(c.id, co.id), Map.of()));
            ch.put("entity", List.of(s.e, s.s, s.g));
            ch.put("average", List.of(avg[0], avg[1], avg[2]));
            ch.put("history", scoring.history(co.id));
        } else {
            List<String> names = new ArrayList<>();
            List<Double> e = new ArrayList<>(), s = new ArrayList<>(), g = new ArrayList<>();
            for (ScoreRow r : rows) if (r.score.isStarted()) { names.add(r.company.name); e.add(r.score.e); s.add(r.score.s); g.add(r.score.g); }
            ch.put("names", names); ch.put("e", e); ch.put("s", s); ch.put("g", g);
        }
        m.addAttribute("charts", ch);
        return "results";
    }
}
