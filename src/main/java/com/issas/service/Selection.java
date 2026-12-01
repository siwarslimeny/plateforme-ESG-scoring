package com.issas.service;

import com.issas.model.*;
import org.springframework.stereotype.Component;

import java.util.List;

/** Resolves which audit cycle and which entity are selected in the pages. */
@Component
public class Selection {
    private final DataStore db;

    public Selection(DataStore db) { this.db = db; }

    /** Cycles that hold (or can hold) answers: everything except drafts. */
    public List<Campaign> openOrClosed() {
        return db.campaigns.stream().filter(c -> !"Draft".equals(c.status)).toList();
    }

    public Campaign campaign(Long id) {
        List<Campaign> l = openOrClosed();
        if (l.isEmpty()) return null;
        if (id != null) for (Campaign c : l) if (c.id.equals(id)) return c;
        for (Campaign c : l) if ("Active".equals(c.status)) return c;
        return l.get(l.size() - 1);
    }

    public List<Company> companiesFor(Campaign c) { return c == null ? List.of() : db.participants(c); }

    /** Selected entity, defaulting to the first one of the cycle. */
    public Company company(Long id, Campaign c) {
        List<Company> l = companiesFor(c);
        if (l.isEmpty()) return null;
        if (id != null) for (Company co : l) if (co.id.equals(id)) return co;
        return l.get(0);
    }

    /** Selected entity, or null when none was picked. */
    public Company companyOrNull(Long id, Campaign c) {
        if (id == null) return null;
        for (Company co : companiesFor(c)) if (co.id.equals(id)) return co;
        return null;
    }
}
