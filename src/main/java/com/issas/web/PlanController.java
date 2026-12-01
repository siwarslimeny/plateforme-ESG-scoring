package com.issas.web;

import com.issas.model.*;
import com.issas.service.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;

/** Analysis and action plan, with a simple follow-up of each action. */
@Controller
public class PlanController {
    private final DataStore db;
    private final AnalysisService analysis;
    private final Selection sel;
    private final I18n i18n;

    public PlanController(DataStore db, AnalysisService analysis, Selection sel, I18n i18n) {
        this.db = db; this.analysis = analysis; this.sel = sel; this.i18n = i18n;
    }

    @GetMapping("/plan")
    public String plan(@RequestParam(required = false) Long campaign, @RequestParam(required = false) Long company, Model m) {
        Campaign c = sel.campaign(campaign);
        Company co = sel.company(company, c);
        m.addAttribute("campaigns", sel.openOrClosed());
        m.addAttribute("campaign", c);
        m.addAttribute("campaignLabel", i18n.campaignName(c));
        m.addAttribute("companies", sel.companiesFor(c));
        m.addAttribute("company", co);
        if (c != null && co != null) {
            AnalysisService.Analysis a = analysis.generate(c.id, co.id);
            m.addAttribute("a", a);
            if (a.available) {
                m.addAttribute("chart", Map.of(
                        "current", List.of(a.current.e, a.current.s, a.current.g, a.current.overall),
                        "projected", List.of(a.projected.e, a.projected.s, a.projected.g, a.projected.overall)));
                m.addAttribute("done", a.recs.stream().filter(r -> "Done".equals(r.status)).count());
            }
        }
        return "plan";
    }

    @PostMapping("/plan/action")
    public String action(@RequestParam Long campaign, @RequestParam Long company, @RequestParam String code,
                         @RequestParam String status, @RequestParam(defaultValue = "") String owner,
                         @RequestParam(defaultValue = "") String due, RedirectAttributes ra) {
        String back = "redirect:/plan?campaign=" + campaign + "&company=" + company;
        if (!List.of("Todo", "Doing", "Done").contains(status) || db.questions.stream().noneMatch(q -> q.code.equals(code))) return back;
        ActionItem it = new ActionItem();
        it.status = status; it.owner = owner.trim(); it.due = due.trim();
        db.actions.put(db.key(campaign, company) + ":" + code, it);
        Flash.ok(ra, "flash.plan.saved", code);
        return back;
    }
}
