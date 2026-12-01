package com.issas.web;

import com.issas.model.User;
import com.issas.service.DataStore;
import jakarta.servlet.http.HttpSession;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class GlobalModel {
    private final DataStore db;
    private final com.issas.service.I18n i18n;

    public GlobalModel(DataStore db, com.issas.service.I18n i18n) { this.db = db; this.i18n = i18n; }

    @ModelAttribute
    public void common(HttpSession session, Model m) {
        m.addAttribute("user", (User) session.getAttribute("user"));
        m.addAttribute("chartLabels", i18n.chartLabels());
        m.addAttribute("organisation", db.settings.organisation);
    }
}
