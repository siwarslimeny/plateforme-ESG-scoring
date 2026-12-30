package com.issas.service;

import com.issas.engine.*;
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

    // ---- indicators, data fields and components (texts come from the message bundles)
    /** Indicator name (the original criterion wording, kept under q.CODE.text). */
    public String indName(Indicator i) { return get("q." + i.code + ".text", i.code); }
    public String indName(String code) { return get("q." + code + ".text", code); }
    /** Recommended action of an indicator. */
    public String indAction(String code) { return get("q." + code + ".action", code); }
    public String field(String key) { return get("f." + key, key); }
    public String unit(String u) { return u == null || u.isEmpty() || u.equals("n") || u.equals("yn") ? "" : get("unit." + u, u); }
    public String comp(String code, String id) { return get("comp." + code + "." + id, id); }
    public String info(String key) { return get("info." + key, key); }
    public String infoUnit(String key) { return get("infou." + key, ""); }
    public String group(String code) { return code.equals("GEN") ? get("self.general", "General") : indName(code); }

    /** Number without useless decimals (locale independent, so it is safe in input values). */
    public static String num(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "";
        if (v == Math.rint(v) && Math.abs(v) < 1e15) return String.valueOf((long) v);
        String t = Math.abs(v) >= 100 ? String.format(Locale.ROOT, "%.1f", v) : Math.abs(v) >= 1 ? String.format(Locale.ROOT, "%.2f", v) : String.format(Locale.ROOT, "%.4f", v);
        if (t.contains(".")) t = t.replaceAll("0+$", "").replaceAll("\\.$", "");
        return t;
    }

    /** Measured value of a component, with its unit (Yes/No for facts). */
    public String value(ComponentResult c) {
        if (c.value == null) return c.notApplicable ? get("res.na", "n/a") : get("res.missing", "—");
        if (c.component.kind == Kind.CHECK) return get(c.value >= 0.5 ? "c.yes" : "c.no", c.value >= 0.5 ? "Yes" : "No");
        String u = unit(c.component.unit);
        return num(c.value) + (u.isEmpty() ? "" : " " + u);
    }

    /** Target of a component, with its unit. */
    public String target(ComponentResult c) {
        if (c.component.kind == Kind.CHECK) return get("c.yes", "Yes");
        String u = unit(c.component.unit);
        return num(c.target) + (u.isEmpty() ? "" : " " + u);
    }

    /** Renders a data consistency warning: {code, small, big}. */
    public String warning(String[] w) { return msg("warn." + w[0], field(w[1]), field(w[2])); }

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
