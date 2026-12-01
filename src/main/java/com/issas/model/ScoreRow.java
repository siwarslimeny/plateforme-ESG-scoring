package com.issas.model;

public class ScoreRow {
    public Company company;
    public Score score;
    public Double prev;
    public String status;

    public ScoreRow(Company company, Score score, Double prev, String status) {
        this.company = company; this.score = score; this.prev = prev; this.status = status;
    }

    public Double getDelta() {
        if (prev == null || !score.isStarted()) return null;
        return Math.round((score.overall - prev) * 10) / 10.0;
    }
}
