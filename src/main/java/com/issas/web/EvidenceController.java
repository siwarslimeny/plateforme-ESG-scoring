package com.issas.web;

import com.issas.model.*;
import com.issas.service.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Supporting documents attached to the self-assessment (no approval workflow: they are the auditor's own files). */
@Controller
@RequestMapping("/evidence")
public class EvidenceController {
    private static final Set<String> ALLOWED = Set.of("pdf", "doc", "docx", "xls", "xlsx", "csv", "txt", "png", "jpg", "jpeg");
    private final DataStore db;
    private final Selection sel;
    private final I18n i18n;
    private final Path dir;

    public EvidenceController(DataStore db, Selection sel, I18n i18n, @Value("${issas.upload-dir}") String uploadDir) throws IOException {
        this.db = db; this.sel = sel; this.i18n = i18n;
        this.dir = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(dir);
    }

    private Evidence find(Long id) { return db.evidence.stream().filter(x -> x.id.equals(id)).findFirst().orElse(null); }

    private static String extension(String original) {
        return original.contains(".") ? original.substring(original.lastIndexOf('.') + 1).toLowerCase() : "";
    }

    private static String cleanName(MultipartFile f) {
        return Paths.get(f.getOriginalFilename() == null ? "file" : f.getOriginalFilename()).getFileName().toString();
    }

    @GetMapping
    public String list(@RequestParam(required = false) Long company, @RequestParam(required = false) Long campaign,
                       @RequestParam(required = false) String pillar, @RequestParam(required = false) String q, Model m) {
        List<Evidence> list = new ArrayList<>();
        for (Evidence e : db.evidence) {
            if (company != null && !e.companyId.equals(company)) continue;
            if (campaign != null && !e.campaignId.equals(campaign)) continue;
            if (pillar != null && !pillar.isBlank() && !e.pillar.equals(pillar)) continue;
            if (q != null && !q.isBlank() && !(e.title + " " + e.fileName).toLowerCase().contains(q.toLowerCase())) continue;
            list.add(e);
        }
        list.sort((a, b) -> b.date.compareTo(a.date));
        Map<Long, String> names = new HashMap<>(), camps = new HashMap<>();
        db.companies.forEach(c -> names.put(c.id, c.name));
        db.campaigns.forEach(c -> camps.put(c.id, i18n.campaignName(c)));
        m.addAttribute("items", list);
        m.addAttribute("names", names);
        m.addAttribute("campNames", camps);
        m.addAttribute("companies", db.companies);
        m.addAttribute("campaigns", sel.openOrClosed());
        m.addAttribute("questions", com.issas.engine.Catalog.INDICATORS);
        m.addAttribute("cTotal", db.evidence.size());
        m.addAttribute("cCriteria", db.evidence.stream().map(e -> e.companyId + ":" + e.campaignId + ":" + e.questionCode).filter(k -> !k.endsWith(":")).distinct().count());
        m.addAttribute("cSize", db.evidence.stream().mapToLong(e -> e.size).sum() / 1048576);
        m.addAttribute("fCompany", company); m.addAttribute("fCampaign", campaign); m.addAttribute("fPillar", pillar); m.addAttribute("q", q);
        return "evidence";
    }

    @PostMapping("/upload")
    public String upload(@RequestParam MultipartFile file, @RequestParam String title, @RequestParam String pillar,
                         @RequestParam Long campaign, @RequestParam Long company,
                         @RequestParam(defaultValue = "") String questionCode,
                         @RequestParam(defaultValue = "") String comment,
                         @SessionAttribute("user") User u, RedirectAttributes ra) throws IOException {
        if (db.company(company) == null || db.campaign(campaign) == null) { Flash.err(ra, "flash.ev.invalidSel"); return "redirect:/evidence"; }
        if (file.isEmpty()) { Flash.err(ra, "flash.ev.noFile"); return "redirect:/evidence"; }
        String original = cleanName(file);
        String ext = extension(original);
        if (!ALLOWED.contains(ext)) { Flash.err(ra, "flash.ev.badType", String.join(", ", new TreeSet<>(ALLOWED))); return "redirect:/evidence"; }
        String stored = UUID.randomUUID() + "." + ext;
        Files.copy(file.getInputStream(), dir.resolve(stored), StandardCopyOption.REPLACE_EXISTING);
        Evidence e = new Evidence();
        e.id = db.nextId(); e.campaignId = campaign; e.companyId = company; e.title = title.trim(); e.pillar = pillar;
        e.questionCode = questionCode; e.comment = comment.trim();
        e.fileName = original.replaceAll("[^A-Za-z0-9._ -]", "_"); e.storedName = stored;
        e.size = file.getSize(); e.uploadedBy = u.name; e.date = DataStore.now().substring(0, 10);
        db.evidence.add(0, e);
        Flash.ok(ra, "flash.ev.uploaded");
        return "redirect:/evidence";
    }

    @PostMapping("/replace/{id}")
    public String replace(@PathVariable Long id, @RequestParam MultipartFile file,
                          @SessionAttribute("user") User u, RedirectAttributes ra) throws IOException {
        Evidence e = find(id);
        if (e == null) return "redirect:/evidence";
        if (file.isEmpty()) { Flash.err(ra, "flash.ev.noFile"); return "redirect:/evidence"; }
        String original = cleanName(file);
        String ext = extension(original);
        if (!ALLOWED.contains(ext)) { Flash.err(ra, "flash.ev.badType", String.join(", ", new TreeSet<>(ALLOWED))); return "redirect:/evidence"; }
        String stored = UUID.randomUUID() + "." + ext;
        Files.copy(file.getInputStream(), dir.resolve(stored), StandardCopyOption.REPLACE_EXISTING);
        deleteStored(e);
        e.fileName = original.replaceAll("[^A-Za-z0-9._ -]", "_"); e.storedName = stored; e.size = file.getSize();
        e.uploadedBy = u.name; e.date = DataStore.now().substring(0, 10);
        Flash.ok(ra, "flash.ev.replaced");
        return "redirect:/evidence";
    }

    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        Evidence e = find(id);
        if (e == null) return "redirect:/evidence";
        deleteStored(e);
        db.evidence.remove(e);
        Flash.ok(ra, "flash.ev.deleted");
        return "redirect:/evidence";
    }

    private void deleteStored(Evidence e) {
        if (e.storedName == null) return;
        try {
            Path p = dir.resolve(e.storedName).normalize();
            if (p.startsWith(dir)) Files.deleteIfExists(p);
        } catch (IOException ignored) { }
    }

    @GetMapping("/download/{id}")
    public ResponseEntity<byte[]> download(@PathVariable Long id) throws IOException {
        Evidence e = find(id);
        if (e == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        byte[] data;
        if (e.storedName == null) {
            data = ("ISSAS demo document\nTitle: " + e.title + "\nFile: " + e.fileName + "\n\n(Seeded sample record — no real file attached.)\n").getBytes(StandardCharsets.UTF_8);
        } else {
            Path p = dir.resolve(e.storedName).normalize();
            if (!p.startsWith(dir) || !Files.exists(p)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            data = Files.readAllBytes(p);
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(e.fileName).build().toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM).body(data);
    }
}
