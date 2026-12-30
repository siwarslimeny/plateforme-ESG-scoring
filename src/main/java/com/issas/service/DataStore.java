package com.issas.service;

import com.issas.engine.Factors;
import com.issas.model.*;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory data store (no database required; everything resets on restart).
 * Only the structure is seeded (demo user, entities, cycles). No measurement, document or report is invented:
 * every score comes from data typed in by the user.
 */
@Component
public class DataStore {
    public final List<User> users = new CopyOnWriteArrayList<>();
    public final List<Company> companies = new CopyOnWriteArrayList<>();
    public final List<Campaign> campaigns = new CopyOnWriteArrayList<>();
    public final List<Evidence> evidence = new CopyOnWriteArrayList<>();
    public final List<Report> reports = new CopyOnWriteArrayList<>();
    /** key "campaignId:companyId" -> (field key -> measured value; yes/no stored as 1.0 / 0.0). A missing key = not provided. */
    public final Map<String, Map<String, Double>> data = new ConcurrentHashMap<>();
    /** key "campaignId:companyId" -> Not started | In progress | Completed */
    public final Map<String, String> status = new ConcurrentHashMap<>();
    /** key "campaignId:companyId" -> (indicator code -> source / comment) */
    public final Map<String, Map<String, String>> notes = new ConcurrentHashMap<>();
    /** key "campaignId:companyId:indicatorCode" -> follow-up of the improvement action */
    public final Map<String, ActionItem> actions = new ConcurrentHashMap<>();
    public final Settings settings = new Settings();
    /** Emission / conversion factors (editable in Settings). */
    public volatile Factors factors = new Factors();
    /** Threshold overrides "INDICATOR.component" -> {worst, target}; empty = reference defaults. */
    public final Map<String, double[]> thresholds = new ConcurrentHashMap<>();

    private final AtomicLong seq = new AtomicLong(1000);
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public long nextId() { return seq.incrementAndGet(); }
    public static String now() { return LocalDateTime.now().format(TS); }
    public String key(Long campaignId, Long companyId) { return campaignId + ":" + companyId; }
    public String statusOf(Long campaignId, Long companyId) { return status.getOrDefault(key(campaignId, companyId), "Not started"); }
    public boolean hasData(Long campaignId, Long companyId) {
        Map<String, Double> m = data.get(key(campaignId, companyId));
        return m != null && !m.isEmpty();
    }

    public Company company(Long id) { return id == null ? null : companies.stream().filter(c -> c.id.equals(id)).findFirst().orElse(null); }
    public Campaign campaign(Long id) { return id == null ? null : campaigns.stream().filter(c -> c.id.equals(id)).findFirst().orElse(null); }

    public List<Company> participants(Campaign c) {
        List<Company> out = new ArrayList<>();
        for (Long id : c.companyIds) { Company co = company(id); if (co != null) out.add(co); }
        return out;
    }

    /** Closest earlier campaign that holds data. */
    public Campaign previous(Campaign c) {
        Campaign best = null;
        for (Campaign p : campaigns) {
            if (p.id < c.id && data.keySet().stream().anyMatch(k -> k.startsWith(p.id + ":"))) best = p;
        }
        return best;
    }

    @PostConstruct
    public void seed() {
        User me = new User(1L, "Amine Trabelsi", "audit@issas.tn", "Issas@2026");
        me.phone = "+216 71 000 111";
        users.add(me);

        // Placeholder entities: edit or replace them in the Entities page. Headcount is the only figure used as a default.
        String[][] cs = {
            {"Carthage Textiles", "Textile & Apparel", "Monastir", "420", "Leila Hamdi", "contact@carthage-textiles.tn", "Active"},
            {"Medina Agro Foods", "Agri-food", "Sousse", "260", "Sami Bouzid", "info@medina-agro.tn", "Active"},
            {"Sahara Solar Tech", "Renewable Energy", "Tozeur", "135", "Rania Kefi", "hello@sahara-solar.tn", "Active"},
            {"Tunis Logistics", "Transport & Logistics", "Radès", "610", "Mehdi Zouari", "ops@tunislogistics.tn", "Active"},
            {"Ifriqiya Cement", "Construction Materials", "Bizerte", "890", "Nadia Ferchichi", "esg@ifriqiya-cement.tn", "Active"},
            {"Djerba Hospitality", "Tourism & Hospitality", "Djerba", "340", "Walid Chaabane", "direction@djerba-hospitality.tn", "Active"}
        };
        long id = 1;
        for (String[] c : cs) companies.add(new Company(id++, c[0], c[1], c[2], Integer.parseInt(c[3]), c[4], c[5], c[6]));

        campaigns.add(new Campaign(1L, "Audit 2025", 2025, "2025-03-01", "2025-06-30", "Closed",
                "Baseline internal audit of all entities against ISO 14001 and ISO 26000.", List.of(1L, 2L, 3L, 4L, 5L, 6L)));
        campaigns.add(new Campaign(2L, "Audit 2026", 2026, "2026-09-01", "2026-12-15", "Active",
                "Second annual self-assessment cycle.", List.of(1L, 2L, 3L, 4L, 5L, 6L)));
        campaigns.add(new Campaign(3L, "Audit 2027", 2027, "2027-03-01", "2027-06-30", "Draft",
                "Next annual cycle (to be opened in spring).", List.of(1L, 2L, 3L, 4L, 5L, 6L)));
    }
}
