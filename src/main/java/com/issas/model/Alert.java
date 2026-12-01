package com.issas.model;

/** A computed reminder shown on the dashboard (nothing is stored). */
public class Alert {
    public String type, key;
    public String[] args;

    public Alert(String type, String key, Object... a) {
        this.type = type; this.key = key;
        this.args = new String[a.length];
        for (int i = 0; i < a.length; i++) this.args[i] = String.valueOf(a[i]);
    }
}
