package com.issas.engine;

/** One measurable part of an indicator: a metric compared with a worst and a target value. */
public final class Component {
    public final String id, metric;
    public final Kind kind;
    public final double worst, target;
    public final int weight;
    /** Unit of the metric, shown next to the value (e.g. "%", "kWh/kDT"). */
    public final String unit;

    public Component(String id, Kind kind, String metric, double worst, double target, int weight, String unit) {
        this.id = id; this.kind = kind; this.metric = metric; this.worst = worst; this.target = target;
        this.weight = weight; this.unit = unit;
    }

    public boolean isNumeric() { return kind != Kind.CHECK; }
}
