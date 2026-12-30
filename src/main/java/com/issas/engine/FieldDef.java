package com.issas.engine;

/** One piece of raw data the entity has to provide (a number or a yes/no fact). */
public final class FieldDef {
    public final String key, group, unit;
    public final boolean yesNo;

    public FieldDef(String key, String group, String unit, boolean yesNo) {
        this.key = key; this.group = group; this.unit = unit; this.yesNo = yesNo;
    }
}
