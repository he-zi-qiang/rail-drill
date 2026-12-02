package com.zwzl.drill;

import java.util.List;

/** 剧情节点中的关键动作（来自 drill_node.key_actions；expectTurn 为本节点内的期望轮次） */
public record KeyAction(String code, String name, boolean required, String dimension,
                        int weight, int expectTurn, String clauseCode, List<String> keywords) {
    public KeyAction(String code, String name, boolean required, String dimension, int weight, int expectTurn, String clauseCode) {
        this(code, name, required, dimension, weight, expectTurn, clauseCode, List.of());
    }
}
