package com.issas.web;

import com.issas.config.LangInterceptor;
import com.issas.engine.*;
import com.issas.model.*;
import com.issas.service.DataStore;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;

@Controller
@RequestMapping("/settings")
public class SettingsController {
    private final DataStore db;
    private final LocaleResolver locales;

    public SettingsController(DataStore db, LocaleResolver locales) { this.db = db; this.locales = locales; }

    @GetMapping
    public String view(Model m) {
        m.addAttribute("settings", db.settings);
        m.addAttribute("indicatorCount", Catalog.INDICATORS.size());
        m.addAttribute("factors", db.factors);
        m.addAttribute("indicators", Catalog.INDICATORS);
        Map<String, double[]> thr = new HashMap<>();
        for (Indicator i : Catalog.INDICATORS)
            for (Component c : i.components)
                if (c.isNumeric()) { double[] o = db.thresholds.get(i.code + "." + c.id); thr.put(i.code + "." + c.id, o != null ? o : new double[]{c.worst, c.target}); }
        m.addAttribute("thr", thr);
        return "settings";
    }

    @PostMapping("/profile")
    public String profile(@RequestParam String name, @RequestParam String email, @RequestParam(defaultValue = "") String phone,
                          @RequestParam(defaultValue = "fr") String language,
                          @SessionAttribute("user") User u, HttpServletRequest req, HttpServletResponse res, RedirectAttributes ra) {
        String lang = LangInterceptor.SUPPORTED.contains(language) ? language : "fr";
        u.name = name.trim(); u.email = email.trim().toLowerCase(); u.phone = phone.trim(); u.language = lang;
        locales.setLocale(req, res, Locale.forLanguageTag(lang));   // the interface switches immediately
        req.getSession(true).setAttribute("langChosen", Boolean.TRUE);
        Flash.ok(ra, "flash.settings.profileUpdated");
        return "redirect:/settings";
    }

    @PostMapping("/password")
    public String password(@RequestParam String current, @RequestParam String next, @RequestParam String confirm,
                           @SessionAttribute("user") User u, RedirectAttributes ra) {
        if (!u.password.equals(current)) Flash.err(ra, "flash.settings.pwWrong");
        else if (next.length() < 8) Flash.err(ra, "flash.settings.pwShort");
        else if (!next.equals(confirm)) Flash.err(ra, "flash.settings.pwMismatch");
        else { u.password = next; Flash.ok(ra, "flash.settings.pwChanged"); }
        return "redirect:/settings";
    }

    @PostMapping("/organisation")
    public String organisation(@RequestParam String organisation, RedirectAttributes ra) {
        if (organisation.isBlank()) { Flash.err(ra, "flash.settings.orgEmpty"); return "redirect:/settings"; }
        db.settings.organisation = organisation.trim();
        Flash.ok(ra, "flash.settings.orgUpdated");
        return "redirect:/settings";
    }

    @PostMapping("/scoring")
    public String scoring(@RequestParam int weightE, @RequestParam int weightS, @RequestParam int weightG, RedirectAttributes ra) {
        if (weightE < 0 || weightS < 0 || weightG < 0 || weightE + weightS + weightG != 100) {
            Flash.err(ra, "flash.settings.weightsInvalid");
        } else {
            db.settings.weightE = weightE; db.settings.weightS = weightS; db.settings.weightG = weightG;
            Flash.ok(ra, "flash.settings.weightsUpdated");
        }
        return "redirect:/settings";
    }

    private static Double dbl(String v) {
        try { double d = Double.parseDouble(v.trim().replace(',', '.')); return Double.isNaN(d) || Double.isInfinite(d) ? null : d; }
        catch (Exception e) { return null; }
    }

    /** Emission and conversion factors used to turn consumption into kWh and CO2e. */
    @PostMapping("/factors")
    public String factors(@RequestParam Map<String, String> p, RedirectAttributes ra) {
        Factors f = db.factors.copy();
        String[] keys = {"efDiesel", "efGasoline", "efLpg", "efGas", "efGrid", "kwhDiesel", "kwhGasoline", "kwhLpg", "kwhGas"};
        double[] v = new double[keys.length];
        for (int i = 0; i < keys.length; i++) {
            Double d = p.get(keys[i]) == null ? null : dbl(p.get(keys[i]));
            if (d == null || d <= 0) { Flash.err(ra, "flash.settings.factorsInvalid"); return "redirect:/settings"; }
            v[i] = d;
        }
        f.efDiesel = v[0]; f.efGasoline = v[1]; f.efLpg = v[2]; f.efGas = v[3]; f.efGrid = v[4];
        f.kwhDiesel = v[5]; f.kwhGasoline = v[6]; f.kwhLpg = v[7]; f.kwhGas = v[8];
        db.factors = f;
        Flash.ok(ra, "flash.settings.factorsUpdated");
        return "redirect:/settings";
    }

    /** Reference thresholds (worst -> score 0, target -> score 100) of the numeric components. */
    @PostMapping("/thresholds")
    public String thresholds(@RequestParam Map<String, String> p, @RequestParam(defaultValue = "save") String action, RedirectAttributes ra) {
        if ("reset".equals(action)) { db.thresholds.clear(); Flash.ok(ra, "flash.settings.thresholdsReset"); return "redirect:/settings"; }
        Map<String, double[]> next = new HashMap<>();
        for (Indicator i : Catalog.INDICATORS) {
            for (Component c : i.components) {
                if (!c.isNumeric()) continue;
                String id = i.code + "." + c.id;
                Double w = p.get("w_" + id) == null ? null : dbl(p.get("w_" + id)), t = p.get("t_" + id) == null ? null : dbl(p.get("t_" + id));
                if (w == null || t == null || w.equals(t) || (c.kind == Kind.HIGHER && w > t) || (c.kind == Kind.LOWER && w < t)) {
                    Flash.err(ra, "flash.settings.thresholdInvalid", id);
                    return "redirect:/settings";
                }
                if (w != c.worst || t != c.target) next.put(id, new double[]{w, t});
            }
        }
        db.thresholds.clear();
        db.thresholds.putAll(next);
        Flash.ok(ra, "flash.settings.thresholdsUpdated");
        return "redirect:/settings";
    }
}
