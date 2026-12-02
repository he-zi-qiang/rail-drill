package com.zwzl.kb.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.zwzl.common.BizException;
import com.zwzl.common.ErrorCode;
import com.zwzl.kb.entity.KbChunk;
import com.zwzl.kb.entity.KbDocument;
import com.zwzl.kb.mapper.KbChunkMapper;
import com.zwzl.kb.mapper.KbDocumentMapper;
import jakarta.annotation.PostConstruct;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 规章知识库（M4）：按条切片、混合检索。
 * 检索由两路排序经 RRF（k=60）融合：① 中文二元组覆盖度；② 关键短语精确命中次数。
 * 问题中含条号（“第十三条”“3.2 条”）时先按条号直查。切片数量为数千条以内，全部载入内存检索。
 * （设计中的向量检索需百炼 text-embedding-v4，配置 DASHSCOPE_API_KEY 后可作为第三路接入，本版未启用。）
 */
@Service
public class KbService {
    public static final double REFUSE_THRESHOLD = 0.25;
    private static final Pattern ARTICLE = Pattern.compile("(第[一二三四五六七八九十百零\\d]+条|\\d+\\.\\d+)");
    private final KbChunkMapper chunkMapper;
    private final KbDocumentMapper docMapper;
    private final List<KbChunk> index = new CopyOnWriteArrayList<>();

    public KbService(KbChunkMapper chunkMapper, KbDocumentMapper docMapper) { this.chunkMapper = chunkMapper; this.docMapper = docMapper; }

    @PostConstruct
    public void load() { index.clear(); index.addAll(chunkMapper.selectList(null)); }

    public record Hit(KbChunk chunk, double score) {}

    /** 混合检索 Top-k；返回结果附 0~1 的归一化相关度（二元组覆盖率） */
    public List<Hit> search(String question, int k) {
        String q = question.replaceAll("\\s", "");
        Matcher m = ARTICLE.matcher(q);
        if (m.find()) {
            String art = m.group(1);
            List<Hit> direct = index.stream().filter(c -> art.equals(c.getArticleNo()) || c.getClauseCode().endsWith("-" + art))
                    .map(c -> new Hit(c, 1.0)).toList();
            if (!direct.isEmpty()) return direct.subList(0, Math.min(k, direct.size()));
        }
        // 相关度只按问题中的实词计算：去掉“应该、什么、怎么”等疑问和语气成分，否则问法越口语化覆盖率越低、容易误拒答
        String core = stripFunctionWords(q);
        Set<String> qb = bigrams(core.isEmpty() ? q : core);
        Map<Long, Double> cover = new HashMap<>(), exact = new HashMap<>();
        for (KbChunk c : index) {
            String text = searchText(c);
            Set<String> cb = bigrams(text);
            long hit = qb.stream().filter(cb::contains).count();
            cover.put(c.getId(), qb.isEmpty() ? 0 : (double) hit / qb.size());
            exact.put(c.getId(), (double) phrases(q).stream().filter(text::contains).count());
        }
        Map<Long, Double> rrf = new HashMap<>();
        rank(cover).forEach((id, r) -> rrf.merge(id, 1.0 / (60 + r), Double::sum));
        rank(exact).forEach((id, r) -> rrf.merge(id, 1.0 / (60 + r), Double::sum));
        return index.stream().filter(c -> cover.get(c.getId()) > 0)
                .sorted(Comparator.comparingDouble((KbChunk c) -> -rrf.get(c.getId())))
                .limit(k).map(c -> new Hit(c, cover.get(c.getId()))).toList();
    }

    public List<KbChunk> byScene(String sceneTag, int k) {
        return index.stream().filter(c -> c.getSceneTags() != null && c.getSceneTags().contains(sceneTag)).limit(k).toList();
    }

    public KbChunk byClause(String clauseCode) {
        return index.stream().filter(c -> c.getClauseCode().equals(clauseCode)).findFirst().orElse(null);
    }

    public List<KbChunk> byIds(Collection<Long> ids) { return index.stream().filter(c -> ids.contains(c.getId())).toList(); }

    public KbDocument doc(Long id) { return docMapper.selectById(id); }

    public List<KbDocument> documents() { return docMapper.selectList(Wrappers.<KbDocument>lambdaQuery().orderByAsc(KbDocument::getId)); }

    public List<KbChunk> chunks(Long docId) {
        return index.stream().filter(c -> c.getDocId().equals(docId)).toList();
    }

    /** 上传文档（PDF 或纯文本）：按“第X条”或“X.Y”切片，增量加入索引 */
    @Transactional
    public KbDocument upload(String filename, byte[] data, String docCode, String title, boolean simulated, long userId, String sceneTag) {
        if (docMapper.selectCount(Wrappers.<KbDocument>lambdaQuery().eq(KbDocument::getDocCode, docCode)) > 0) throw new BizException(ErrorCode.PARAM_INVALID);
        String text;
        try {
            text = filename.toLowerCase().endsWith(".pdf") ? new PDFTextStripper().getText(Loader.loadPDF(data)) : new String(data, StandardCharsets.UTF_8);
        } catch (Exception e) { throw new BizException(ErrorCode.KB_PARSE_FAILED); }
        KbDocument d = new KbDocument();
        d.setDocCode(docCode); d.setTitle(title); d.setDocType("PLAN"); d.setIsSimulated(simulated ? 1 : 0); d.setFilePath(filename);
        d.setParseStatus("DONE"); d.setUploadedBy(userId); d.setCreateTime(LocalDateTime.now());
        docMapper.insert(d);
        List<String[]> parts = split(text);
        if (parts.isEmpty()) throw new BizException(ErrorCode.KB_PARSE_FAILED);
        for (String[] p : parts) {
            KbChunk c = new KbChunk();
            c.setDocId(d.getId()); c.setArticleNo(p[0]); c.setClauseCode(docCode + "-" + p[0]); c.setContent(p[1]);
            c.setChapter(p[2]); c.setSceneTags(sceneTag); c.setCreateTime(LocalDateTime.now());
            chunkMapper.insert(c); index.add(c);
        }
        d.setChunkCount(parts.size()); docMapper.updateById(d);
        return d;
    }

    /** 切片：行首为“第X条”或“X.Y”的开始新条款；超过 600 字的条款按句号再切 */
    static List<String[]> split(String text) {
        List<String[]> out = new ArrayList<>();
        Pattern head = Pattern.compile("^\\s*(第[一二三四五六七八九十百零\\d]+条|\\d+\\.\\d+)\\s*(.*)$");
        Pattern chapterHead = Pattern.compile("^\\s*#*\\s*(第[一二三四五六七八九十百零\\d]+章.*)$");
        String no = null, chapter = null, noChapter = null; StringBuilder buf = new StringBuilder();
        for (String line : text.split("\\R")) {
            String plain = line.replace("*", "");
            Matcher ch = chapterHead.matcher(plain);
            if (ch.find()) {
                if (no != null) addPart(out, no, buf.toString(), noChapter);
                no = null; chapter = ch.group(1).trim(); continue;
            }
            Matcher m = head.matcher(plain);
            if (m.find()) {
                if (no != null) addPart(out, no, buf.toString(), noChapter);
                no = m.group(1); noChapter = chapter; buf = new StringBuilder(m.group(2));
            } else if (no != null) buf.append(plain.trim());
        }
        if (no != null) addPart(out, no, buf.toString(), noChapter);
        return out;
    }

    /** 返回 {条号, 条文, 所属章节（可为 null）} */
    private static void addPart(List<String[]> out, String no, String content, String chapter) {
        String c = content.trim();
        if (c.isEmpty()) return;
        if (c.length() <= 600) { out.add(new String[]{no, c, chapter}); return; }
        int part = 1; StringBuilder b = new StringBuilder();
        for (String s : c.split("(?<=。)")) {
            if (b.length() + s.length() > 600 && b.length() > 0) { out.add(new String[]{no + "-" + part++, b.toString(), chapter}); b = new StringBuilder(); }
            b.append(s);
        }
        if (b.length() > 0) out.add(new String[]{part == 1 ? no : no + "-" + part, b.toString(), chapter});
    }

    /** 参与检索的文本：章节标题 + 条文。条文常省略场景名（如火灾条款只写“火情”），带上章节标题才能被“车站火灾”类问题命中 */
    static String searchText(KbChunk c) {
        return (c.getChapter() == null ? "" : c.getChapter()) + c.getContent();
    }

    private static final Pattern FUNCTION_WORDS = Pattern.compile("请问|应该|应当|需要|怎么办|怎样|怎么|如何|什么|哪些|哪个|是否|能否|可以|第一步|先做|吗|呢|吧|啊");

    static String stripFunctionWords(String q) {
        return FUNCTION_WORDS.matcher(q).replaceAll("");
    }

    static Set<String> bigrams(String s) {
        String t = s.replaceAll("[^\\p{IsHan}A-Za-z0-9]", "");
        Set<String> out = new HashSet<>();
        for (int i = 0; i + 1 < t.length(); i++) out.add(t.substring(i, i + 2));
        return out;
    }

    private static List<String> phrases(String q) {
        List<String> out = new ArrayList<>();
        String t = q.replaceAll("[^\\p{IsHan}]", " ");
        for (String w : t.split("\\s+")) for (int len = 4; len <= Math.min(6, w.length()); len++)
            for (int i = 0; i + len <= w.length(); i++) out.add(w.substring(i, i + len));
        return out;
    }

    private static Map<Long, Integer> rank(Map<Long, Double> scores) {
        List<Long> ids = new ArrayList<>(scores.keySet());
        ids.sort(Comparator.comparingDouble((Long id) -> -scores.get(id)));
        Map<Long, Integer> r = new HashMap<>();
        for (int i = 0; i < ids.size(); i++) r.put(ids.get(i), i + 1);
        return r;
    }
}
