package com.issas.web;

import com.issas.config.LangInterceptor;
import com.issas.model.*;
import com.issas.service.DataStore;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Locale;

@Controller
@RequestMapping("/settings")
public class SettingsController {
    private final DataStore db;
    private final LocaleResolver locales;

    public SettingsController(DataStore db, LocaleResolver locales) { this.db = db; this.locales = locales; }

    @GetMapping
    public String view(Model m) {
        m.addAttribute("settings", db.settings);
        m.addAttribute("questionCount", db.questions.size());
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
}
