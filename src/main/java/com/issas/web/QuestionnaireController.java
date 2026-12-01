package com.issas.web;

import com.issas.model.*;
import com.issas.service.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** The self-assessment questionnaire: the auditor answers directly, no validation step. */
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
        Map<String, List<Question>> groups = new LinkedHashMap<>();
        groups.put("E", new ArrayList<>()); groups.put("S", new ArrayList<>()); groups.put("G", new ArrayList<>());
        for (Question q : db.questions) groups.computeIfAbsent(q.pillar, k -> new ArrayList<>()).add(q);
        m.addAttribute("groups", groups);
        List<String> scale = new ArrayList<>();
        for (int i = 0; i <= 4; i++) scale.add(i18n.msg("scale." + i));
        m.addAttribute("scale", scale);
        m.addAttribute("allQuestions", db.questions);
        if (c != null && co != null) {
            String st = db.statusOf(c.id, co.id);
            boolean active = "Active".equals(c.status);
            m.addAttribute("status", st);
            m.addAttribute("answers", db.answers.getOrDefault(db.key(c.id, co.id), Map.of()));
            m.addAttribute("notes", db.notes.getOrDefault(db.key(c.id, co.id), Map.of()));
            m.addAttribute("score", scoring.score(c.id, co.id));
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
        Map<Long, Integer> m = new HashMap<>(db.answers.getOrDefault(k, Map.of()));
        Map<Long, String> nt = new HashMap<>(db.notes.getOrDefault(k, Map.of()));
        p.forEach((key, v) -> {
            try {
                if (key.startsWith("a_")) {
                    long qid = Long.parseLong(key.substring(2));
                    int val = Integer.parseInt(v);
                    if (val >= 0 && val <= 4 && db.question(qid) != null) m.put(qid, val);
                } else if (key.startsWith("n_")) {
                    long qid = Long.parseLong(key.substring(2));
                    if (db.question(qid) != null) { if (v.isBlank()) nt.remove(qid); else nt.put(qid, v.trim().length() > 500 ? v.trim().substring(0, 500) : v.trim()); }
                }
            } catch (NumberFormatException ignored) { }
        });
        db.answers.put(k, new ConcurrentHashMap<>(m));
        db.notes.put(k, new ConcurrentHashMap<>(nt));
        if ("complete".equals(action)) {
            long answered = db.questions.stream().filter(q -> m.containsKey(q.id)).count();
            if (answered < db.questions.size()) {
                db.status.put(k, "In progress");
                Flash.err(ra, "flash.q.incomplete", db.questions.size(), answered);
                return back;
            }
            db.status.put(k, "Completed");
            Flash.ok(ra, "flash.q.completed");
        } else {
            db.status.put(k, "In progress");
            Flash.ok(ra, "flash.q.saved");
        }
        return back;
    }

    /** Reopens a completed self-assessment so the answers can be amended (only while the cycle is active). */
    @PostMapping("/reopen")
    public String reopen(@RequestParam Long campaign, @RequestParam Long company, RedirectAttributes ra) {
        String back = "redirect:/questionnaires?campaign=" + campaign + "&company=" + company;
        Campaign c = db.campaign(campaign);
        if (c == null || !"Active".equals(c.status) || !db.statusOf(campaign, company).equals("Completed")) { Flash.err(ra, "flash.q.cannotReopen"); return back; }
        db.status.put(db.key(campaign, company), "In progress");
        Flash.ok(ra, "flash.q.reopened");
        return back;
    }

    /** Creates a question, or updates it when an id is given. Edited questions keep the text typed by the user in every language. */
    @PostMapping("/bank/save")
    public String save(@RequestParam(required = false) Long id, @RequestParam String pillar, @RequestParam String code,
                       @RequestParam String text, @RequestParam String ref, @RequestParam int weight,
                       @RequestParam String recommendation, RedirectAttributes ra) {
        String cd = code.trim().toUpperCase();
        if (!List.of("E", "S", "G").contains(pillar) || weight < 1 || weight > 3 || cd.isBlank()) { Flash.err(ra, "flash.bank.invalid"); return "redirect:/questionnaires"; }
        if (db.questions.stream().anyMatch(q -> q.code.equals(cd) && !q.id.equals(id))) { Flash.err(ra, "flash.bank.dupCode", cd); return "redirect:/questionnaires"; }
        Question q = id == null ? null : db.question(id);
        if (q == null) {
            Question nq = new Question(db.nextId(), pillar, cd, text.trim(), ref.trim(), weight, recommendation.trim());
            nq.custom = true;
            db.questions.add(nq);
            Flash.ok(ra, "flash.bank.added");
        } else {
            q.pillar = pillar; q.code = cd; q.text = text.trim(); q.ref = ref.trim(); q.weight = weight; q.action = recommendation.trim();
            q.custom = true;
            Flash.ok(ra, "flash.bank.updated", cd);
        }
        return "redirect:/questionnaires";
    }

    @PostMapping("/bank/delete/{id}")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        Question q = db.question(id);
        if (q != null) { db.questions.remove(q); Flash.ok(ra, "flash.bank.removed", q.code); }
        return "redirect:/questionnaires";
    }
}
