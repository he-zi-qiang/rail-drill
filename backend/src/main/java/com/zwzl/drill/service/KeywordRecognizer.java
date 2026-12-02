package com.zwzl.drill.service;

import com.zwzl.drill.KeyAction;
import com.zwzl.drill.model.Violation;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * 关键词动作识别（DRILL_ACTION 场景的兜底实现）。
 * 关键词前 3 个字内出现否定词（没、未、不、别）时不算命中，例如“还没确认安全”。
 * 第 15 周接入 M8 AI 网关后，本类作为大模型识别失败时的降级方案。
 */
@Component
public class KeywordRecognizer {
    private static final String NEGATIONS = "没未不别";

    public List<String> actions(String text, Collection<KeyAction> candidates) {
        List<String> hits = new ArrayList<>();
        for (KeyAction a : candidates) if (matches(text, a.keywords())) hits.add(a.code());
        return hits;
    }

    public List<String> violations(String text, Collection<Violation> candidates) {
        List<String> hits = new ArrayList<>();
        for (Violation v : candidates) if (matches(text, v.keywords())) hits.add(v.code());
        return hits;
    }

    boolean matches(String text, List<String> keywords) {
        String t = text.replace(" ", "");
        for (String kw : keywords) {
            String k = kw.replace(" ", "");
            int from = 0, i;
            while ((i = t.indexOf(k, from)) >= 0) {
                String before = t.substring(Math.max(0, i - 3), i);
                boolean negated = before.chars().anyMatch(c -> NEGATIONS.indexOf(c) >= 0);
                if (!negated) return true;
                from = i + k.length();
            }
        }
        return false;
    }
}
