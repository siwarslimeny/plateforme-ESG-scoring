package com.issas.engine;

/** Result of one component: the measured value and its 0-100 score (null when it could not be computed). */
public final class ComponentResult {
    public final Component component;
    /** Measured value; null = data missing. */
    public final Double value;
    /** Score 0-100; null = missing data or not applicable. */
    public final Double score;
    public final boolean notApplicable;
    /** Effective thresholds used (after any override). */
    public final double worst, target;

    public ComponentResult(Component c, Double value, Double score, boolean notApplicable, double worst, double target) {
        this.component = c; this.value = value; this.score = score; this.notApplicable = notApplicable;
        this.worst = worst; this.target = target;
    }

    public boolean isEvaluated() { return score != null; }
    public boolean isMissing() { return score == null && !notApplicable; }
}
