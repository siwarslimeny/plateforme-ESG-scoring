package com.issas.service;

import com.issas.model.*;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

import java.util.*;

/** Translation helper, available in templates as ${@i18n.xxx(...)}. Uses the locale of the current request. */
@Component
public class I18n {
    private final MessageSource ms;
    private final DataStore db;

    public I18n(MessageSource ms, DataStore db) { this.ms = ms; this.db = db; }

    private Locale loc() { return LocaleContextHolder.getLocale(); }

    public String get(String code, String def) { return ms.getMessage(code, null, def, loc()); }

    public String msg(String code, Object... args) {
        Object[] a = new Object[args.length];
        for (int i = 0; i < a.length; i++) a[i] = args[i] == null ? "" : String.valueOf(args[i]);
        return ms.getMessage(code, a.length == 0 ? null : a, code, loc());
    }

    /** prefix.raw (spaces replaced by underscores), falling back to the raw value. */
    public String t(String prefix, String raw) {
        if (raw == null) return "";
        return get(prefix + "." + raw.replace(' ', '_'), raw);
    }

    public String status(String s) { return t("status", s); }
    public String tier(String s) { return t("tier", s); }
    public String level(String s) { return t("level", s); }
    public String timeline(String s) { return t("timeline", s); }
    public String reportType(String s) { return t("report.type", s); }
    public String sector(String s) { return t("sector", s); }
    public String pillar(String p) { return get("pillar." + p, p); }

    /** Campaign names and descriptions of the demo data follow the viewer's language; user-typed ones are shown as typed. */
    public String campaignName(Campaign c) { return c == null ? "" : c.custom ? c.name : get("camp." + c.id + ".name", c.name); }
    public String campaignDesc(Campaign c) { return c == null ? "" : c.custom ? c.description : get("camp." + c.id + ".desc", c.description); }

    public String reportTitle(Report r) {
        Campaign c = db.campaign(r.campaignId);
        Company co = db.company(r.companyId);
        String cn = c == null ? "" : campaignName(c);
        return r.companyId == null || co == null ? msg("report.title.portfolio", cn) : msg("report.title.company", co.name, cn);
    }

    public String qText(Question q) { return q.custom ? q.text : get("q." + q.code + ".text", q.text); }
    public String qAction(Question q) { return q.custom ? q.action : get("q." + q.code + ".action", q.action); }

    /** Labels used by the JavaScript charts. */
    public Map<String, String> chartLabels() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("e", pillar("E")); m.put("s", pillar("S")); m.put("g", pillar("G"));
        for (String k : new String[]{"overall", "current", "previous", "projected", "entity", "average", "avgScore"})
            m.put(k, get("chart." + k, k));
        return m;
    }

    /** Renders an alert in the current language. */
    public String alert(Alert a) { return msg("alert." + a.key, (Object[]) a.args); }
}
