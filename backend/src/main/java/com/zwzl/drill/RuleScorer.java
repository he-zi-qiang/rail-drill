package com.zwzl.drill;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 规则计分（何梓强，M1）。
 * SAFETY / REPORT：25 × 已命中必做动作权重 ÷ 该维度必做动作总权重 − 该维度违规扣分；
 * TIMELINESS：25 − Σ(动作权重 ÷ 全部必做权重 × 25 × 扣减率)，按期 0、每晚一轮 30%、未完成 100%；
 * 各维度截断到 [0, 25]。
 */
@Component
public class RuleScorer {

    public DimensionScores score(List<KeyAction> actions, Set<String> hit,
                                 Map<String, Integer> hitTurn, Map<String, Integer> penalty) {
        List<KeyAction> required = actions.stream().filter(KeyAction::required).toList();
        double safety = ratio(required, hit, "SAFETY") - penalty.getOrDefault("SAFETY", 0);
        double report = ratio(required, hit, "REPORT") - penalty.getOrDefault("REPORT", 0);
        double totalWeight = required.stream().mapToInt(KeyAction::weight).sum();
        double late = 0;
        for (KeyAction a : required) {
            double share = a.weight() / totalWeight * 25;
            Integer turn = hit.contains(a.code()) ? hitTurn.get(a.code()) : null;
            double rate = turn == null ? 1.0 : Math.min(1.0, 0.3 * Math.max(0, turn - a.expectTurn()));
            late += share * rate;
        }
        double timeliness = 25 - late - penalty.getOrDefault("TIMELINESS", 0);
        return new DimensionScores(round(clamp(safety)), round(clamp(report)), round(clamp(timeliness)));
    }

    private double ratio(List<KeyAction> required, Set<String> hit, String dimension) {
        int all = 0, got = 0;
        for (KeyAction a : required) {
            if (!dimension.equals(a.dimension())) continue;
            all += a.weight();
            if (hit.contains(a.code())) got += a.weight();
        }
        return all == 0 ? 25 : 25.0 * got / all;
    }

    /** 总分 = 规则分 + AI 沟通分 − 额外扣分，截断到 [0, 100] */
    public double finalScore(DimensionScores rule, double aiScore, double extraDeduction) {
        return round(Math.max(0, Math.min(100, rule.ruleScore() + aiScore - extraDeduction)));
    }

    private static double clamp(double v) { return Math.max(0, Math.min(25, v)); }
    private static double round(double v) { return Math.round(v * 100) / 100.0; }
}
