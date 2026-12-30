package com.issas.engine;

import java.util.List;

/** Result of one indicator. {@code score} is null when it could not be evaluated (missing data) or is not applicable. */
public final class IndicatorResult {
    public final Indicator indicator;
    public final List<ComponentResult> components;
    public final Double score;
    /** Share (0-100) of the applicable component weight for which data was available. */
    public final double coverage;
    public final boolean notApplicable;

    public IndicatorResult(Indicator i, List<ComponentResult> comps, Double score, double coverage, boolean notApplicable) {
        this.indicator = i; this.components = comps; this.score = score; this.coverage = coverage; this.notApplicable = notApplicable;
    }

    public boolean isEvaluated() { return score != null; }
    public boolean isMissing() { return score == null && !notApplicable; }

    /** Evaluated component with the lowest score (the first thing to improve), or null. */
    public ComponentResult weakest() {
        ComponentResult w = null;
        for (ComponentResult c : components) if (c.isEvaluated() && (w == null || c.score < w.score)) w = c;
        return w;
    }
}
