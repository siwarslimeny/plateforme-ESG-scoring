package com.issas.model;

public class Question {
    public Long id;
    public String pillar, code, text, ref, action;
    public int weight;
    /** true once an admin created or edited the question: the raw text is shown instead of the bundled translation. */
    public boolean custom;

    public Question(Long id, String pillar, String code, String text, String ref, int weight, String action) {
        this.id = id; this.pillar = pillar; this.code = code; this.text = text;
        this.ref = ref; this.weight = weight; this.action = action;
    }
}
