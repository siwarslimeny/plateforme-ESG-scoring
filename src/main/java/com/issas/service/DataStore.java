package com.issas.service;

import com.issas.model.*;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/** In-memory data store seeded with demo data (no database required; everything resets on restart). */
@Component
public class DataStore {
    public final List<User> users = new CopyOnWriteArrayList<>();
    public final List<Company> companies = new CopyOnWriteArrayList<>();
    public final List<Campaign> campaigns = new CopyOnWriteArrayList<>();
    public final List<Question> questions = new CopyOnWriteArrayList<>();
    public final List<Evidence> evidence = new CopyOnWriteArrayList<>();
    public final List<Report> reports = new CopyOnWriteArrayList<>();
    /** key "campaignId:companyId" -> (questionId -> level 0..4) */
    public final Map<String, Map<Long, Integer>> answers = new ConcurrentHashMap<>();
    /** key "campaignId:companyId" -> Not started | In progress | Completed */
    public final Map<String, String> status = new ConcurrentHashMap<>();
    /** key "campaignId:companyId" -> (questionId -> free-text justification) */
    public final Map<String, Map<Long, String>> notes = new ConcurrentHashMap<>();
    /** key "campaignId:companyId:questionCode" -> follow-up of the improvement action */
    public final Map<String, ActionItem> actions = new ConcurrentHashMap<>();
    public final Settings settings = new Settings();

    private final AtomicLong seq = new AtomicLong(1000);
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public long nextId() { return seq.incrementAndGet(); }
    public static String now() { return LocalDateTime.now().format(TS); }
    public String key(Long campaignId, Long companyId) { return campaignId + ":" + companyId; }
    public String statusOf(Long campaignId, Long companyId) { return status.getOrDefault(key(campaignId, companyId), "Not started"); }

    public Company company(Long id) { return id == null ? null : companies.stream().filter(c -> c.id.equals(id)).findFirst().orElse(null); }
    public Campaign campaign(Long id) { return id == null ? null : campaigns.stream().filter(c -> c.id.equals(id)).findFirst().orElse(null); }
    public Question question(Long id) { return questions.stream().filter(q -> q.id.equals(id)).findFirst().orElse(null); }

    public List<Company> participants(Campaign c) {
        List<Company> out = new ArrayList<>();
        for (Long id : c.companyIds) { Company co = company(id); if (co != null) out.add(co); }
        return out;
    }

    /** Closest earlier campaign that holds answers. */
    public Campaign previous(Campaign c) {
        Campaign best = null;
        for (Campaign p : campaigns) {
            if (p.id < c.id && answers.keySet().stream().anyMatch(k -> k.startsWith(p.id + ":"))) best = p;
        }
        return best;
    }

    @PostConstruct
    public void seed() {
        User me = new User(1L, "Amine Trabelsi", "audit@issas.tn", "Issas@2026");
        me.phone = "+216 71 000 111";
        users.add(me);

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

        String[][] qs = {
            {"E", "E1", "Documented environmental policy communicated to staff and stakeholders", "ISO 14001 §5.2", "2", "Approve and publish a top-management environmental policy and cascade it through onboarding and site signage."},
            {"E", "E2", "Environmental aspects and impacts identified and evaluated", "ISO 14001 §6.1.2", "3", "Build an environmental aspects & impacts register per site and review it every year."},
            {"E", "E3", "Compliance with Tunisian environmental legislation is monitored", "ISO 14001 §6.1.3 / §9.1.2", "3", "Set up a legal-requirements register with named owners and a quarterly compliance check."},
            {"E", "E4", "Energy consumption measured with reduction targets", "ISO 14001 §6.2", "3", "Install sub-metering, define kWh-per-unit KPIs and a 3-year reduction target; assess rooftop solar."},
            {"E", "E5", "Water use monitored and efficiency measures applied", "ISO 14001 §8.1", "2", "Meter water by process, fix leaks and reuse treated water where feasible."},
            {"E", "E6", "Waste segregated, recycled and hazardous waste properly handled", "ISO 14001 §8.1", "2", "Introduce waste segregation at source and contract certified hazardous-waste handlers."},
            {"E", "E7", "Greenhouse-gas emissions (Scope 1 & 2) inventoried", "ISO 14001 §9.1", "3", "Run a GHG Protocol Scope 1 & 2 inventory and publish a baseline year."},
            {"E", "E8", "Emergency preparedness for environmental incidents", "ISO 14001 §8.2", "1", "Document emergency scenarios and run an annual spill and fire drill."},
            {"S", "S1", "Occupational health & safety management system in place", "ISO 26000 §6.4.6", "3", "Formalise an OHS management system with incident tracking and safety committees."},
            {"S", "S2", "Fair labour practices and non-discrimination", "ISO 26000 §6.4 / §6.3.7", "2", "Publish an HR policy on fair pay, working hours and non-discrimination, and audit it yearly."},
            {"S", "S3", "Training and skills development programmes", "ISO 26000 §6.4.7", "2", "Create an annual training plan with a training-hours-per-employee target."},
            {"S", "S4", "Gender equality and inclusion measures", "ISO 26000 §6.3.7", "2", "Set gender-balance and inclusion targets and track pay-gap and promotion rates."},
            {"S", "S5", "Community engagement and local development", "ISO 26000 §6.8", "1", "Define a community investment plan with measurable local impact."},
            {"S", "S6", "Customer data protection and product safety", "ISO 26000 §6.7", "2", "Align with the Tunisian personal-data law (INPDP) and add product-safety checks."},
            {"S", "S7", "Employee grievance mechanism", "ISO 26000 §6.3.6", "1", "Open a confidential grievance channel with response-time commitments."},
            {"S", "S8", "Social responsibility in the supply chain", "ISO 26000 §6.6.6", "2", "Add social criteria to supplier onboarding and audit key suppliers."},
            {"G", "G1", "Governance structure with ESG oversight", "ISO 26000 §6.2", "3", "Assign ESG oversight to a board member or committee with a formal charter."},
            {"G", "G2", "Code of ethics and anti-corruption policy", "ISO 26000 §6.6.3", "3", "Adopt a code of ethics and anti-corruption policy and train all managers."},
            {"G", "G3", "Transparent stakeholder reporting", "ISO 26000 §7.5", "2", "Publish an annual sustainability report aligned with a recognised ESG framework."},
            {"G", "G4", "Risk management includes ESG risks", "ISO 26000 §6.2", "2", "Integrate ESG risks into the enterprise risk register."},
            {"G", "G5", "Board diversity and independence", "ISO 26000 §6.2", "1", "Add independent directors and set board diversity goals."},
            {"G", "G6", "Whistleblower protection", "ISO 26000 §6.6.3", "2", "Implement a protected whistleblowing channel."},
            {"G", "G7", "Responsible procurement policy", "ISO 26000 §6.6.6", "1", "Define a responsible procurement policy with ESG criteria."},
            {"G", "G8", "Regular ESG performance review by management", "ISO 26000 §7.7", "2", "Institute quarterly ESG KPI reviews in management meetings."}
        };
        long qid = 1;
        for (String[] q : qs) questions.add(new Question(qid++, q[0], q[1], q[2], q[3], Integer.parseInt(q[4]), q[5]));

        campaigns.add(new Campaign(1L, "Audit 2025", 2025, "2025-03-01", "2025-06-30", "Closed",
                "Baseline internal audit of all entities against ISO 14001 and ISO 26000.", List.of(1L, 2L, 3L, 4L, 5L, 6L)));
        campaigns.add(new Campaign(2L, "Audit 2026", 2026, "2026-09-01", "2026-12-15", "Active",
                "Second annual self-assessment cycle.", List.of(1L, 2L, 3L, 4L, 5L, 6L)));
        campaigns.add(new Campaign(3L, "Audit 2027", 2027, "2027-03-01", "2027-06-30", "Draft",
                "Next annual cycle (to be opened in spring).", List.of(1L, 2L, 3L, 4L, 5L, 6L)));

        double[][] prof = {
            {.55, .60, .50}, {.60, .65, .55}, {.90, .70, .75}, {.45, .55, .60}, {.40, .50, .55}, {.55, .70, .50}};
        for (long co = 1; co <= 6; co++) {
            seedAnswers(1L, co, prof[(int) co - 1], -0.09, co * 11, null);
            status.put(key(1L, co), "Completed");
        }
        for (long co = 1; co <= 4; co++) seedAnswers(2L, co, prof[(int) co - 1], 0.04, co * 29, null);
        seedAnswers(2L, 5L, prof[4], 0.04, 145, Set.of("E", "S"));
        for (long co = 1; co <= 3; co++) status.put(key(2L, co), "Completed");
        status.put(key(2L, 4L), "In progress");
        status.put(key(2L, 5L), "In progress");
        answers.get(key(2L, 4L)).keySet().removeIf(q -> q % 5 == 0);      // a few criteria still to answer
        answers.get(key(2L, 5L)).keySet().removeIf(q -> q % 3 == 0);

        addEvidence(1L, 2L, 1L, "E4", "Energy audit report 2026", "E", "energy-audit-2026.pdf", 2_400_000, "2026-09-12");
        addEvidence(2L, 2L, 1L, "S1", "OHS committee minutes", "S", "ohs-committee-minutes.pdf", 540_000, "2026-09-14");
        addEvidence(3L, 2L, 3L, "E7", "GHG inventory Scope 1 & 2", "E", "ghg-inventory-2025.xlsx", 880_000, "2026-09-18");
        addEvidence(4L, 2L, 3L, "G2", "Code of ethics v3", "G", "code-of-ethics-v3.pdf", 310_000, "2026-09-20");
        addEvidence(5L, 2L, 4L, "E6", "Hazardous waste contracts", "E", "waste-contracts.pdf", 1_200_000, "2026-10-02");
        addEvidence(6L, 2L, 4L, "S3", "Training register 2026", "S", "training-register.xlsx", 260_000, "2026-10-03");
        addEvidence(7L, 2L, 5L, "E3", "Environmental compliance register", "E", "compliance-register.pdf", 190_000, "2026-10-06");
        addEvidence(8L, 1L, 2L, "G3", "Sustainability report 2024", "G", "sustainability-report-2024.pdf", 4_800_000, "2025-05-20");

        reports.add(new Report(1L, "", "Portfolio", 1L, null, me.name, "2025-07-08"));
        reports.add(new Report(2L, "", "Company", 2L, 1L, me.name, "2026-10-05"));
    }

    private void seedAnswers(Long camp, Long co, double[] base, double shift, long seed, Set<String> pillars) {
        Random r = new Random(seed);
        Map<Long, Integer> m = new ConcurrentHashMap<>();
        for (Question q : questions) {
            if (pillars != null && !pillars.contains(q.pillar)) continue;
            int i = q.pillar.equals("E") ? 0 : q.pillar.equals("S") ? 1 : 2;
            int v = (int) Math.round((base[i] + shift) * 4 + (r.nextDouble() * 2 - 1) * 1.1);
            m.put(q.id, Math.max(0, Math.min(4, v)));
        }
        answers.put(key(camp, co), m);
    }

    private void addEvidence(Long id, Long camp, Long co, String code, String title, String pillar, String file,
                             long size, String date) {
        Evidence e = new Evidence();
        e.id = id; e.campaignId = camp; e.companyId = co; e.questionCode = code; e.title = title;
        e.pillar = pillar; e.fileName = file; e.storedName = null; e.size = size; e.uploadedBy = "Amine Trabelsi";
        e.date = date;
        evidence.add(e);
    }
}
