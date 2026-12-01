package com.issas.model;

/** A supporting document attached to the self-assessment. There is no approval step: it is the auditor's own file. */
public class Evidence {
    public Long id, campaignId, companyId;
    public String questionCode = "", title, pillar, fileName, storedName, uploadedBy, date, comment = "";
    public long size;

    public String getSizeLabel() {
        if (size < 1024) return size + " B";
        if (size < 1048576) return (size / 1024) + " KB";
        return String.format(java.util.Locale.ROOT, "%.1f MB", size / 1048576.0);
    }
}
