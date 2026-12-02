package com.zwzl.drill.service;

import com.zwzl.drill.KeyAction;
import com.zwzl.drill.model.Violation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 关键词兜底识别：否定词过滤、空格与一句多动作 */
class KeywordRecognizerTest {
    private final KeywordRecognizer rec = new KeywordRecognizer();
    private final List<KeyAction> actions = List.of(
            new KeyAction("A01", "按压站台紧急停车按钮", true, "SAFETY", 10, 1, "YA01-3.1", List.of("紧急停车", "紧停")),
            new KeyAction("A02", "确认人员状态与物品位置", true, "SAFETY", 10, 2, "YA01-3.3", List.of("受伤", "确认", "位置")));

    @Test
    void negatedSentenceIsNotAHit() {
        assertEquals(List.of(), rec.actions("我还没确认安全", actions));
        assertEquals(List.of(), rec.actions("先不按紧急停车", actions));
    }

    @Test
    void laterPositiveMentionStillCounts() {
        assertEquals(List.of("A02"), rec.actions("刚才没确认，现在请让我再次确认一下", actions));
    }

    @Test
    void oneSentenceMayHitSeveralActionsAndIgnoresSpaces() {
        assertEquals(List.of("A01", "A02"), rec.actions("已按 紧 停，您受伤了吗", actions));
    }

    @Test
    void violationIsRecognized() {
        List<Violation> v = List.of(new Violation("V01", "让乘客自行拉拽被夹物品", 5, "SAFETY", List.of("自己拉", "拽出来"), "YA01-3.3"));
        assertEquals(List.of("V01"), rec.violations("您自己拉一下", v));
        assertEquals(List.of(), rec.violations("请不要自己拉", v));
    }
}
