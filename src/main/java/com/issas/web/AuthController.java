package com.issas.web;

import com.issas.model.User;
import com.issas.service.DataStore;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Locale;
import java.util.Optional;

@Controller
public class AuthController {
    private final DataStore db;
    private final LocaleResolver locales;

    public AuthController(DataStore db, LocaleResolver locales) { this.db = db; this.locales = locales; }

    @GetMapping("/")
    public String root() { return "redirect:/home"; }

    @GetMapping("/login")
    public String login(HttpSession s) {
        return s.getAttribute("user") != null ? "redirect:/dashboard" : "login";
    }

    @PostMapping("/login")
    public String doLogin(@RequestParam String email, @RequestParam String password,
                          HttpServletRequest req, HttpServletResponse res, RedirectAttributes ra) {
        Optional<User> found = db.users.stream()
                .filter(u -> u.email.equalsIgnoreCase(email.trim()) && u.password.equals(password)).findFirst();
        if (found.isEmpty()) { Flash.err(ra, "flash.login.invalid"); return "redirect:/login"; }
        User u = found.get();
        HttpSession s = req.getSession(true);
        req.changeSessionId();
        s.setAttribute("user", u);
        u.lastLogin = DataStore.now();
        if (s.getAttribute("langChosen") != null) {
            u.language = locales.resolveLocale(req).getLanguage();      // language picked on the login page wins
        } else {
            locales.setLocale(req, res, Locale.forLanguageTag(u.language)); // otherwise use the saved preference
        }
        return "redirect:/dashboard";
    }

    @GetMapping("/logout")
    public String logout(HttpServletRequest req, HttpServletResponse res) {
        Locale cur = locales.resolveLocale(req);
        HttpSession s = req.getSession(false);
        if (s != null) s.invalidate();
        locales.setLocale(req, res, cur);
        return "redirect:/home";
    }
}
