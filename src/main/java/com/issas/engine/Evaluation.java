package com.issas.engine;

import java.util.*;

/** Full result of the evaluation of one entity for one cycle. */
public final class Evaluation {
    public final List<IndicatorResult> indicators = new ArrayList<>();
    /** Pillar scores 0-100 (0 when the pillar has no evaluated indicator, see {@link #evaluated}). */
    public double e, s, g, overall;
    /** Number of evaluated indicators per pillar and in total, and number of applicable indicators. */
    public int evaluated, applicable;
    /** Share (0-100) of the applicable indicator weight that could be evaluated: the reliability of the score. */
    public double coverage;
    public final Map<String, Double> info = new LinkedHashMap<>();
    /** Data consistency problems: {code, field1, field2...}. */
    public final List<String[]> warnings = new ArrayList<>();

    public IndicatorResult get(String code) {
        for (IndicatorResult r : indicators) if (r.indicator.code.equals(code)) return r;
        return null;
    }
}
