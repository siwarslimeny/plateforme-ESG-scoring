package com.issas.web;

import com.issas.engine.*;
import com.issas.model.*;
import com.issas.service.*;
import org.springframework.http.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;
import java.util.*;

@Controller
@RequestMapping("/reports")
public class ReportController {
    private final DataStore db;
    private final ScoringService scoring;
    private final AnalysisService analysis;
    private final Selection sel;
    private final I18n i18n;

    public ReportController(DataStore db, ScoringService scoring, AnalysisService analysis, Selection sel, I18n i18n) {
        this.db = db; this.scoring = scoring; this.analysis = analysis; this.sel = sel; this.i18n = i18n;
    }

    private Report find(Long id) { return db.reports.stream().filter(x -> x.id.equals(id)).findFirst().orElse(null); }

    @GetMapping
    public String list(Model m) {
        m.addAttribute("reports", db.reports.stream().sorted((a, b) -> b.id.compareTo(a.id)).toList());
        Map<Long, String> cn = new HashMap<>(), co = new HashMap<>();
        db.campaigns.forEach(c -> cn.put(c.id, i18n.campaignName(c)));
        db.companies.forEach(c -> co.put(c.id, c.name));
        m.addAttribute("campaignNames", cn);
        m.addAttribute("companyNames", co);
        m.addAttribute("campaigns", sel.openOrClosed());
        m.addAttribute("companies", db.companies);
        return "reports";
    }

    @PostMapping("/generate")
    public String generate(@RequestParam Long campaign, @RequestParam(required = false) Long company,
                           @SessionAttribute("user") User u, RedirectAttributes ra) {
        Campaign c = db.campaign(campaign);
        if (c == null) { Flash.err(ra, "flash.report.needCampaign"); return "redirect:/reports"; }
        Company co = db.company(company);
        Report r = new Report(db.nextId(), "", co == null ? "Portfolio" : "Company", campaign, co == null ? null : co.id, u.name, DataStore.now().substring(0, 10));
        db.reports.add(r);
        Flash.ok(ra, "flash.report.generated");
        return "redirect:/reports/view/" + r.id;
    }

    @GetMapping("/view/{id}")
    public String view(@PathVariable Long id, Model m) {
        Report r = find(id);
        if (r == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, Flash.t("error.reportNotFound"));
        Campaign c = db.campaign(r.campaignId);
        m.addAttribute("report", r);
        m.addAttribute("campaign", c);
        m.addAttribute("campaignLabel", i18n.campaignName(c));
        if (c == null) return "report-view";
        if (r.companyId == null) {
            List<ScoreRow> rows = scoring.rows(c, null);
            m.addAttribute("rows", rows);
            m.addAttribute("avg", scoring.averages(rows));
        } else {
            Company co = db.company(r.companyId);
            m.addAttribute("company", co);
            if (co != null) {
                Evaluation ev = scoring.evaluate(c.id, co.id);
                m.addAttribute("score", scoring.toScore(ev));
                m.addAttribute("prevOverall", scoring.prevOverall(co.id, c));
                m.addAttribute("details", ev.indicators);
                m.addAttribute("info", ev.info);
                m.addAttribute("warnings", ev.warnings.stream().map(i18n::warning).toList());
                m.addAttribute("notes", db.notes.getOrDefault(db.key(c.id, co.id), Map.of()));
                m.addAttribute("a", analysis.generate(c.id, co.id));
                m.addAttribute("status", db.statusOf(c.id, co.id));
            }
        }
        return "report-view";
    }

    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        Report r = find(id);
        if (r != null) { db.reports.remove(r); Flash.ok(ra, "flash.report.deleted"); }
        return "redirect:/reports";
    }

    @GetMapping("/export/{id}")
    public ResponseEntity<byte[]> export(@PathVariable Long id) {
        Report r = find(id);
        if (r == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        Campaign c = db.campaign(r.campaignId);
        StringBuilder sb = new StringBuilder("﻿");
        if (c != null && r.companyId == null) {
            sb.append("Entity,Sector,Environmental,Social,Governance,Overall,Maturity level,Status\n");
            for (ScoreRow row : scoring.rows(c, null))
                sb.append(csv(row.company.name)).append(',').append(csv(row.company.sector)).append(',')
                  .append(row.score.e).append(',').append(row.score.s).append(',').append(row.score.g).append(',')
                  .append(row.score.overall).append(',').append(row.score.rating).append(',').append(csv(row.status)).append('\n');
        } else if (c != null) {
            Map<String, String> nt = db.notes.getOrDefault(db.key(c.id, r.companyId), Map.of());
            Evaluation ev = scoring.evaluate(c.id, r.companyId);
            sb.append("Code,Pillar,Indicator,Reference,Weight,Score (0-100),Data coverage (%),Component,Value,Target,Component score,Source / note\n");
            for (IndicatorResult ir : ev.indicators) {
                Indicator in = ir.indicator;
                String head = in.code + "," + in.pillar + "," + csv(i18n.indName(in)) + "," + csv(in.ref) + "," + in.weight + ","
                        + (ir.score == null ? "" : ir.score) + "," + ir.coverage + ",";
                for (ComponentResult cr : ir.components)
                    sb.append(head).append(csv(i18n.comp(in.code, cr.component.id))).append(',').append(csv(i18n.value(cr))).append(',')
                      .append(csv(i18n.target(cr))).append(',').append(cr.score == null ? "" : cr.score).append(',').append(csv(nt.get(in.code))).append('\n');
            }
            sb.append('\n').append("Calculated metric,Value\n");
            ev.info.forEach((k, v) -> sb.append(csv(i18n.info(k) + " (" + i18n.infoUnit(k) + ")")).append(',').append(I18n.num(v)).append('\n'));
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("issas-report-" + id + ".csv").build().toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8)).body(sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static String csv(String s) { return "\"" + (s == null ? "" : s.replace("\"", "\"\"")) + "\""; }
}
