package com.zwzl.drill;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 对应报告 5.1.4 节的计算示例与 6.3 节的单元测试 UT-01～UT-06 */
class RuleScorerTest {
    private final RuleScorer scorer = new RuleScorer();

    private static final List<KeyAction> ACTIONS = List.of(
            new KeyAction("A01", "按紧急停车", true, "SAFETY", 10, 1, "YA01-3.1"),
            new KeyAction("A02", "确认人员状态", true, "SAFETY", 10, 2, "YA01-3.3"),
            new KeyAction("A03", "规范报告行调", true, "REPORT", 10, 1, "YA01-3.2"),
            new KeyAction("A04", "报告措施并请示", true, "REPORT", 10, 2, "YA01-3.4"),
            new KeyAction("A05", "处置完毕报告", true, "REPORT", 5, 1, "YA01-3.6"),
            new KeyAction("A06", "客运广播安抚", true, "SAFETY", 5, 2, "YA01-4.1"));

    @Test
    void exampleFromReport() {
        Set<String> hit = Set.of("A01", "A02", "A03", "A04", "A05");
        Map<String, Integer> turns = Map.of("A01", 1, "A02", 3, "A03", 1, "A04", 4, "A05", 1);
        DimensionScores d = scorer.score(ACTIONS, hit, turns, Map.of("SAFETY", 5));
        assertEquals(15.0, d.safety());
        assertEquals(25.0, d.report());
        assertEquals(18.0, d.timeliness());
        assertEquals(58.0, d.ruleScore());
        assertEquals(76.0, scorer.finalScore(d, 20, 2));
    }

    @Test
    void penaltyIsClampedToZero() {
        DimensionScores d = scorer.score(ACTIONS, Set.of(), Map.of(), Map.of("SAFETY", 40));
        assertEquals(0.0, d.safety());
        assertEquals(0.0, d.report());
        assertEquals(0.0, d.timeliness());
    }

    @Test
    void allOnTimeGetsFullRuleScore() {
        Map<String, Integer> turns = Map.of("A01", 1, "A02", 2, "A03", 1, "A04", 2, "A05", 1, "A06", 2);
        DimensionScores d = scorer.score(ACTIONS, turns.keySet(), turns, Map.of());
        assertEquals(75.0, d.ruleScore());
        assertEquals(d, scorer.score(ACTIONS, turns.keySet(), turns, Map.of()));       // 相同输入结果一致
    }

    /** 晚 1、3、4 轮分别扣该动作时效分的 30%、90%、100%（封顶） */
    @Test
    void lateDeductionIsCappedAtFullShare() {
        KeyAction a = new KeyAction("A01", "按紧急停车", true, "SAFETY", 10, 1, "YA01-3.1");
        assertEquals(17.5, scorer.score(List.of(a), Set.of("A01"), Map.of("A01", 2), Map.of()).timeliness());
        assertEquals(2.5, scorer.score(List.of(a), Set.of("A01"), Map.of("A01", 4), Map.of()).timeliness());
        assertEquals(0.0, scorer.score(List.of(a), Set.of("A01"), Map.of("A01", 5), Map.of()).timeliness());
        assertEquals(0.0, scorer.score(List.of(a), Set.of("A01"), Map.of("A01", 9), Map.of()).timeliness());
    }

    /** 某维度没有必做动作时按满分计，非必做动作不影响得分 */
    @Test
    void dimensionWithoutRequiredActionsIsFull() {
        List<KeyAction> one = List.of(new KeyAction("A01", "按紧急停车", true, "SAFETY", 10, 1, "YA01-3.1"),
                new KeyAction("A09", "安抚其他乘客", false, "SAFETY", 10, 1, "YA01-3.5"));
        DimensionScores d = scorer.score(one, Set.of("A01"), Map.of("A01", 1), Map.of());
        assertEquals(25.0, d.safety());
        assertEquals(25.0, d.report());
    }

    @Test
    void finalScoreIsClampedToHundredRange() {
        assertEquals(100.0, scorer.finalScore(new DimensionScores(25, 25, 25), 30, 0));
        assertEquals(0.0, scorer.finalScore(new DimensionScores(0, 0, 0), 3, 10));
    }
}
