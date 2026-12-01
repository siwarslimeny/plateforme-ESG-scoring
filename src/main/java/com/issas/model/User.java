package com.issas.model;

/** The single actor of the platform: the internal auditor who runs the self-assessment. */
public class User {
    public Long id;
    public String name, email, password, phone = "", language = "fr", lastLogin = "—";

    public User(Long id, String name, String email, String password) {
        this.id = id; this.name = name; this.email = email; this.password = password;
    }

    public String getInitials() {
        String[] p = name.trim().split("\\s+");
        String s = p[0].substring(0, 1) + (p.length > 1 ? p[p.length - 1].substring(0, 1) : "");
        return s.toUpperCase();
    }
}
