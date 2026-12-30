package com.issas.model;

/** Scores of one entity for one cycle, computed from the collected data (see ScoringService). */
public class Score {
    public double e, s, g, overall;
    /** Indicators evaluated / total indicators of the catalogue. */
    public int answered, total;
    /** Share (0-100) of the applicable indicator weight that could be evaluated: reliability of the score. */
    public double coverage;
    public String rating;

    public boolean isStarted() { return answered > 0; }
    public String getTier() { return rating == null ? "initial" : rating.toLowerCase(); }
}
