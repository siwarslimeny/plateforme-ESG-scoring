package com.issas.web;

import com.issas.model.*;
import com.issas.service.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;

/** The audited entities (sites, subsidiaries, business units). */
@Controller
@RequestMapping("/companies")
public class CompanyController {
    private final DataStore db;
    private final ScoringService scoring;

    public CompanyController(DataStore db, ScoringService scoring) { this.db = db; this.scoring = scoring; }

    @GetMapping
    public String list(@RequestParam(required = false) String q, @RequestParam(required = false) String sector,
                       @RequestParam(required = false) String status, Model m) {
        List<Company> list = new ArrayList<>();
        for (Company c : db.companies) {
            if (q != null && !q.isBlank() && !(c.name + " " + c.city).toLowerCase().contains(q.toLowerCase())) continue;
            if (sector != null && !sector.isBlank() && !c.sector.equals(sector)) continue;
            if (status != null && !status.isBlank() && !c.status.equals(status)) continue;
            list.add(c);
        }
        Map<Long, Score> scores = new HashMap<>();
        for (Company c : db.companies) { Score s = scoring.latestScore(c.id); if (s != null) scores.put(c.id, s); }
        m.addAttribute("companies", list);
        m.addAttribute("scores", scores);
        m.addAttribute("sectors", db.companies.stream().map(c -> c.sector).distinct().sorted().toList());
        m.addAttribute("q", q); m.addAttribute("fSector", sector); m.addAttribute("fStatus", status);
        m.addAttribute("total", db.companies.size());
        return "companies";
    }

    @PostMapping("/save")
    public String save(@RequestParam(required = false) Long id, @RequestParam String name, @RequestParam String sector,
                       @RequestParam String city, @RequestParam(defaultValue = "0") int employees,
                       @RequestParam String contact, @RequestParam String email, @RequestParam String status,
                       RedirectAttributes ra) {
        Company c = db.company(id);
        if (c == null) {
            db.companies.add(new Company(db.nextId(), name.trim(), sector.trim(), city.trim(), Math.max(0, employees), contact.trim(), email.trim(), status));
            Flash.ok(ra, "flash.company.created", name);
        } else {
            c.name = name.trim(); c.sector = sector.trim(); c.city = city.trim(); c.employees = Math.max(0, employees);
            c.contact = contact.trim(); c.email = email.trim(); c.status = status;
            Flash.ok(ra, "flash.company.updated");
        }
        return "redirect:/companies";
    }

    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        Company c = db.company(id);
        if (c != null) {
            db.companies.remove(c);
            db.campaigns.forEach(x -> x.companyIds.remove(id));
            String suffix = ":" + id;
            db.answers.keySet().removeIf(k -> k.endsWith(suffix));
            db.status.keySet().removeIf(k -> k.endsWith(suffix));
            db.notes.keySet().removeIf(k -> k.endsWith(suffix));
            db.evidence.removeIf(e -> id.equals(e.companyId));
            Flash.ok(ra, "flash.company.deleted");
        }
        return "redirect:/companies";
    }
}
