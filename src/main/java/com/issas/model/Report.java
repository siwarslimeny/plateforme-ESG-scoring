package com.issas.model;

public class Report {
    public Long id, campaignId, companyId;
    public String title, type, createdBy, date;

    public Report(Long id, String title, String type, Long campaignId, Long companyId, String createdBy, String date) {
        this.id = id; this.title = title; this.type = type; this.campaignId = campaignId;
        this.companyId = companyId; this.createdBy = createdBy; this.date = date;
    }
}
