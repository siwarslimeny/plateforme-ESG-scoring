package com.issas.web;

import com.issas.engine.*;
import com.issas.model.*;
import com.issas.service.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Data collection: the entity types in measured figures and facts; scores are computed, never chosen. */
@Controller
@RequestMapping("/questionnaires")
public class QuestionnaireController {
    private final DataStore db;
    private final ScoringService scoring;
    private final Selection sel;
    private final I18n i18n;

    public QuestionnaireController(DataStore db, ScoringService scoring, Selection sel, I18n i18n) {
        this.db = db; this.scoring = scoring; this.sel = sel; this.i18n = i18n;
    }

    @GetMapping
    public String view(@RequestParam(required = false) Long campaign, @RequestParam(required = false) Long company, Model m) {
        Campaign c = sel.campaign(campaign);
        Company co = sel.company(company, c);
        m.addAttribute("campaigns", sel.openOrClosed());
        m.addAttribute("campaign", c);
        m.addAttribute("campaignLabel", i18n.campaignName(c));
        m.addAttribute("companies", sel.companiesFor(c));
        m.addAttribute("company", co);
        Map<String, List<Indicator>> groups = new LinkedHashMap<>();
        groups.put("E", new ArrayList<>()); groups.put("S", new ArrayList<>()); groups.put("G", new ArrayList<>());
        for (Indicator i : Catalog.INDICATORS) groups.get(i.pillar).add(i);
        m.addAttribute("groups", groups);
        m.addAttribute("generalFields", Catalog.GENERAL);
        m.addAttribute("indicators", Catalog.INDICATORS);
        m.addAttribute("factors", db.factors);
        if (c != null && co != null) {
            String st = db.statusOf(c.id, co.id);
            boolean active = "Active".equals(c.status);
            Evaluation ev = scoring.evaluate(c.id, co.id);
            Map<String, String> vals = new HashMap<>();
            db.data.getOrDefault(db.key(c.id, co.id), Map.of()).forEach((k, v) -> vals.put(k, I18n.num(v)));
            Map<String, IndicatorResult> res = new HashMap<>();
            for (IndicatorResult r : ev.indicators) res.put(r.indicator.code, r);
            m.addAttribute("status", st);
            m.addAttribute("vals", vals);
            m.addAttribute("res", res);
            m.addAttribute("ev", ev);
            m.addAttribute("warnings", ev.warnings.stream().map(i18n::warning).toList());
            m.addAttribute("notes", db.notes.getOrDefault(db.key(c.id, co.id), Map.of()));
            m.addAttribute("score", scoring.toScore(ev));
            m.addAttribute("editable", active && !st.equals("Completed"));
            m.addAttribute("canReopen", active && st.equals("Completed"));
            Map<String, Long> docs = new HashMap<>();
            for (Evidence e : db.evidence)
                if (e.campaignId.equals(c.id) && e.companyId.equals(co.id) && e.questionCode != null && !e.questionCode.isBlank())
                    docs.merge(e.questionCode, 1L, Long::sum);
            m.addAttribute("docs", docs);
        }
        return "questionnaires";
    }

    @PostMapping("/answers")
    public String answers(@RequestParam Long campaign, @RequestParam Long company, @RequestParam String action,
                          @RequestParam Map<String, String> p, RedirectAttributes ra) {
        String back = "redirect:/questionnaires?campaign=" + campaign + "&company=" + company;
        Campaign c = db.campaign(campaign);
        if (c == null || !"Active".equals(c.status) || !c.companyIds.contains(company)) { Flash.err(ra, "flash.q.notOpen"); return back; }
        if (db.statusOf(campaign, company).equals("Completed")) { Flash.err(ra, "flash.q.locked"); return back; }
        String k = db.key(campaign, company);
        Map<String, Double> m = new HashMap<>(db.data.getOrDefault(k, Map.of()));
        Map<String, String> nt = new HashMap<>(db.notes.getOrDefault(k, Map.of()));
        List<String> invalid = new ArrayList<>();
        for (Map.Entry<String, String> e : p.entrySet()) {
            String key = e.getKey(), v = e.getValue() == null ? "" : e.getValue().trim();
            if (key.startsWith("f_")) {
                String fk = key.substring(2);
                FieldDef fd = Catalog.field(fk);
                if (fd == null) continue;
                if (v.isEmpty()) { m.remove(fk); continue; }
                try {
                    double d = Double.parseDouble(v.replace(',', '.').replace(" ", ""));
                    if (Double.isNaN(d) || Double.isInfinite(d) || d < 0 || (fd.yesNo && d != 0 && d != 1)) throw new NumberFormatException();
                    m.put(fk, d);
                } catch (NumberFormatException ex) { invalid.add(i18n.field(fk)); }
            } else if (key.startsWith("n_")) {
                String code = key.substring(2);
                if (Catalog.get(code) == null) continue;
                if (v.isEmpty()) nt.remove(code); else nt.put(code, v.length() > 500 ? v.substring(0, 500) : v);
            }
        }
        db.data.put(k, new ConcurrentHashMap<>(m));
        db.notes.put(k, new ConcurrentHashMap<>(nt));
        if (!invalid.isEmpty()) {
            db.status.put(k, "In progress");
            Flash.err(ra, "flash.q.invalid", String.join(", ", invalid));
            return back;
        }
        if ("complete".equals(action)) {
            Score s = scoring.score(campaign, company);
            if (s.coverage < ScoringService.MIN_COVERAGE) {
                db.status.put(k, "In progress");
                Flash.err(ra, "flash.q.incomplete", (int) ScoringService.MIN_COVERAGE, s.coverage);
                return back;
            }
            db.status.put(k, "Completed");
            Flash.ok(ra, "flash.q.completed");
        } else {
            db.status.put(k, m.isEmpty() ? "Not started" : "In progress");
            Flash.ok(ra, "flash.q.saved");
        }
        return back;
    }

    /** Reopens a completed data sheet so the figures can be amended (only while the cycle is active). */
    @PostMapping("/reopen")
    public String reopen(@RequestParam Long campaign, @RequestParam Long company, RedirectAttributes ra) {
        String back = "redirect:/questionnaires?campaign=" + campaign + "&company=" + company;
        Campaign c = db.campaign(campaign);
        if (c == null || !"Active".equals(c.status) || !db.statusOf(campaign, company).equals("Completed")) { Flash.err(ra, "flash.q.cannotReopen"); return back; }
        db.status.put(db.key(campaign, company), "In progress");
        Flash.ok(ra, "flash.q.reopened");
        return back;
    }
}
