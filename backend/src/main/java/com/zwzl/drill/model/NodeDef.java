package com.zwzl.drill.model;

import com.zwzl.drill.KeyAction;

import java.util.List;

/** 解析后的剧情节点 */
public record NodeDef(int seq, String title, String aiRole, String openingLine, int maxTurns,
                      List<KeyAction> actions, List<Violation> violations, List<FallbackOption> options) {
    public List<KeyAction> required() { return actions.stream().filter(KeyAction::required).toList(); }
}
