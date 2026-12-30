package com.issas.engine;

import java.util.List;

/** One of the 24 ESG criteria, now computed from data. Code and weight are those of the original criteria. */
public final class Indicator {
    public final String code, pillar, ref;
    public final int weight;
    public final List<Component> components;
    public final List<FieldDef> fields;

    public Indicator(String code, String pillar, int weight, String ref, List<Component> components, List<FieldDef> fields) {
        this.code = code; this.pillar = pillar; this.weight = weight; this.ref = ref;
        this.components = components; this.fields = fields;
    }
}
