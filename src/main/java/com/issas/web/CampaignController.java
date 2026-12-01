package com.issas.web;

import com.issas.model.*;
import com.issas.service.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;

/** Internal audit cycles. */
@Controller
@RequestMapping("/campaigns")
public class CampaignController {
    private final DataStore db;
    private final ScoringService scoring;

    public CampaignController(DataStore db, ScoringService scoring) { this.db = db; this.scoring = scoring; }

    @GetMapping
    public String list(@RequestParam(required = false) String status, Model m) {
        List<CampaignView> views = new ArrayList<>();
        for (Campaign c : db.campaigns) {
            if (status != null && !status.isBlank() && !c.status.equals(status)) continue;
            CampaignView v = new CampaignView();
            v.campaign = c;
            v.companies = db.participants(c);
            for (Company co : v.companies) {
                String st = db.statusOf(c.id, co.id);
                if (st.equals("Completed")) v.completed++;
                if (st.equals("In progress")) v.inProgress++;
            }
            v.completion = v.companies.isEmpty() ? 0 : v.completed * 100 / v.companies.size();
            double avg = scoring.averages(scoring.rows(c, null))[3];
            v.average = avg > 0 ? avg : null;
            views.add(v);
        }
        Collections.reverse(views);
        m.addAttribute("views", views);
        m.addAttribute("companies", db.companies);
        m.addAttribute("fStatus", status);
        return "campaigns";
    }

    /** Creates a cycle, or updates it when an id is given. */
    @PostMapping("/save")
    public String save(@RequestParam(required = false) Long id, @RequestParam String name, @RequestParam int year,
                       @RequestParam String startDate, @RequestParam String endDate,
                       @RequestParam(defaultValue = "") String description,
                       @RequestParam(required = false) List<Long> companyIds, RedirectAttributes ra) {
        if (companyIds == null || companyIds.isEmpty()) { Flash.err(ra, "flash.campaign.needCompany"); return "redirect:/campaigns"; }
        if (endDate.compareTo(startDate) < 0) { Flash.err(ra, "flash.campaign.badDates"); return "redirect:/campaigns"; }
        Campaign c = db.campaign(id);
        if (c == null) {
            Campaign nc = new Campaign(db.nextId(), name.trim(), year, startDate, endDate, "Draft", description.trim(), companyIds);
            nc.custom = true;
            db.campaigns.add(nc);
            Flash.ok(ra, "flash.campaign.created");
            return "redirect:/campaigns";
        }
        List<String> blocked = new ArrayList<>();
        for (Long old : c.companyIds) {
            if (!companyIds.contains(old) && db.answers.containsKey(db.key(c.id, old))) {
                Company co = db.company(old);
                blocked.add(co == null ? String.valueOf(old) : co.name);
            }
        }
        if (!blocked.isEmpty()) { Flash.err(ra, "flash.campaign.cannotRemove", String.join(", ", blocked)); return "redirect:/campaigns"; }
        c.name = name.trim(); c.year = year; c.startDate = startDate; c.endDate = endDate; c.description = description.trim();
        c.companyIds = new ArrayList<>(companyIds);
        c.custom = true;
        Flash.ok(ra, "flash.campaign.updated");
        return "redirect:/campaigns";
    }

    @PostMapping("/status/{id}")
    public String status(@PathVariable Long id, @RequestParam String to, RedirectAttributes ra) {
        Campaign c = db.campaign(id);
        if (c == null || !List.of("Draft", "Active", "Closed").contains(to)) return "redirect:/campaigns";
        c.status = to;
        Flash.ok(ra, "flash.campaign.status", c.name, Flash.t("status." + to));
        return "redirect:/campaigns";
    }

    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        Campaign c = db.campaign(id);
        if (c != null && "Draft".equals(c.status)) { db.campaigns.remove(c); Flash.ok(ra, "flash.campaign.deleted"); }
        else Flash.err(ra, "flash.campaign.onlyDraft");
        return "redirect:/campaigns";
    }
}
