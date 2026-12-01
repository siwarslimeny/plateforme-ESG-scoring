package com.issas.web;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Flash messages and server-side translations; message keys are resolved in the current request's language. */
public final class Flash {
    private static MessageSource ms;

    private Flash() {}

    static void init(MessageSource m) { ms = m; }

    public static String t(String key, Object... args) {
        if (ms == null) return key;
        Object[] a = new Object[args.length];
        for (int i = 0; i < a.length; i++) a[i] = args[i] == null ? "" : String.valueOf(args[i]);
        return ms.getMessage(key, a.length == 0 ? null : a, key, LocaleContextHolder.getLocale());
    }

    public static void ok(RedirectAttributes ra, String key, Object... args) {
        ra.addFlashAttribute("flash", t(key, args)); ra.addFlashAttribute("flashType", "ok");
    }

    public static void err(RedirectAttributes ra, String key, Object... args) {
        ra.addFlashAttribute("flash", t(key, args)); ra.addFlashAttribute("flashType", "err");
    }
}
