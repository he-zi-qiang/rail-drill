package com.zwzl.kb.service;

import com.zwzl.kb.entity.KbChunk;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 规章检索：章节标题参与匹配、口语化问法不误拒答、库外问题仍拒答 */
class KbServiceTest {

    private static KbChunk chunk(long id, String code, String chapter, String content) {
        KbChunk c = new KbChunk();
        c.setId(id); c.setDocId(1L); c.setClauseCode(code); c.setArticleNo(code.substring(5)); c.setChapter(chapter); c.setContent(content);
        return c;
    }

    @SuppressWarnings("unchecked")
    private static KbService service(KbChunk... chunks) throws Exception {
        KbService s = new KbService(null, null);
        Field f = KbService.class.getDeclaredField("index");
        f.setAccessible(true);
        ((List<KbChunk>) f.get(s)).addAll(List.of(chunks));
        return s;
    }

    private static KbService demo() throws Exception {
        return service(
                chunk(1, "YA01-3.1", "第三章 站台门夹人夹物处置", "发现站台门夹人夹物，立即按压站台紧急停车按钮，阻止列车启动。"),
                chunk(2, "YA01-4.1", "第四章 车站火灾初期处置", "发现或接报车站冒烟、明火时，应立即确认起火位置和燃烧物，并第一时间报告车控室。"),
                chunk(3, "YA01-4.2", "第四章 车站火灾初期处置", "火势较小时就近取用干粉灭火器，站在上风方向对准火焰根部扑救。"));
    }

    @Test
    void colloquialFireQuestionHitsFireClauses() throws Exception {
        List<KbService.Hit> hits = demo().search("车站发生火灾初期，站务员应该先做什么？", 5);
        assertFalse(hits.isEmpty());
        assertTrue(hits.get(0).chunk().getClauseCode().startsWith("YA01-4."), hits.get(0).chunk().getClauseCode());
        assertTrue(hits.get(0).score() >= KbService.REFUSE_THRESHOLD, "score=" + hits.get(0).score());
    }

    @Test
    void offTopicQuestionStaysBelowThreshold() throws Exception {
        List<KbService.Hit> hits = demo().search("地铁票价怎么调整", 5);
        assertTrue(hits.isEmpty() || hits.get(0).score() < KbService.REFUSE_THRESHOLD);
    }

    @Test
    void splitKeepsChapterTitle() {
        List<String[]> parts = KbService.split("## 第四章 车站火灾初期处置\n\n**4.1 发现火情立即报告** 发现冒烟时立即报告车控室。\n**4.2 初期扑救** 就近取用干粉灭火器。\n## 第五章 客运广播\n5.1 广播时机 及时广播。");
        assertEquals(3, parts.size());
        assertEquals("4.1", parts.get(0)[0]);
        assertEquals("第四章 车站火灾初期处置", parts.get(0)[2]);
        assertEquals("第五章 客运广播", parts.get(2)[2]);
    }
}
