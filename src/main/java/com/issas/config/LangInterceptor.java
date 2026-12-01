package com.issas.config;

import com.issas.model.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.LocaleResolver;

import java.util.Locale;
import java.util.Set;

/** Switches the interface language with ?lang=en|fr|ar and remembers it in the session and on the user profile. */
public class LangInterceptor implements HandlerInterceptor {
    public static final Set<String> SUPPORTED = Set.of("en", "fr", "ar");
    private final LocaleResolver resolver;

    public LangInterceptor(LocaleResolver resolver) { this.resolver = resolver; }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
        String lang = req.getParameter("lang");
        if (lang != null && SUPPORTED.contains(lang)) {
            resolver.setLocale(req, res, Locale.forLanguageTag(lang));
            HttpSession s = req.getSession(true);
            s.setAttribute("langChosen", Boolean.TRUE);
            if (s.getAttribute("user") instanceof User u) u.language = lang;
        }
        return true;
    }
}
