package com.issas.engine;

/** How a component turns a measured value into a 0-100 score. */
public enum Kind {
    /** Yes/no fact: yes = 100, no = 0. */
    CHECK,
    /** Higher is better: 0 at {@code worst}, 100 at {@code target} (linear in between). */
    HIGHER,
    /** Lower is better: 100 at {@code target}, 0 at {@code worst} (linear in between). */
    LOWER
}
