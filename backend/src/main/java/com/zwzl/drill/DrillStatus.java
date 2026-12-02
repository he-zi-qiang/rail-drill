package com.zwzl.drill;

import java.util.Map;
import java.util.Set;

/** 演练记录状态：RUNNING → SCORING → SCORED → CONFIRMED；超时无操作 → ABORTED */
public enum DrillStatus {
    RUNNING, SCORING, SCORED, CONFIRMED, ABORTED;

    private static final Map<DrillStatus, Set<DrillStatus>> NEXT = Map.of(
            RUNNING, Set.of(SCORING, ABORTED),
            SCORING, Set.of(SCORED),
            SCORED, Set.of(CONFIRMED),
            CONFIRMED, Set.of(),
            ABORTED, Set.of());

    public boolean canTransitTo(DrillStatus target) { return NEXT.get(this).contains(target); }
}
