package com.zwzl.drill;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.zwzl.drill.DrillStatus.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** 演练记录状态图：只允许图中画出的流转，其余 5×5 组合全部拒绝 */
class DrillStatusTest {
    @Test
    void onlyDesignedTransitionsAreAllowed() {
        Set<String> allowed = Set.of("RUNNING>SCORING", "RUNNING>ABORTED", "SCORING>SCORED", "SCORED>CONFIRMED");
        for (DrillStatus a : values()) for (DrillStatus b : values())
            assertEquals(allowed.contains(a + ">" + b), a.canTransitTo(b), a + " -> " + b);
    }
}
