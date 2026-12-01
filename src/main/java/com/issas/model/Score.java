package com.issas.model;

public class Score {
    public double e, s, g, overall;
    public int answered, total;
    public String rating;

    public boolean isStarted() { return answered > 0; }
    public String getTier() { return rating == null ? "initial" : rating.toLowerCase(); }
}
