package com.zwzl.drill.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zwzl.common.BizException;
import com.zwzl.common.DetailedBizException;
import com.zwzl.common.ErrorCode;
import com.zwzl.drill.entity.DrillNode;
import com.zwzl.drill.entity.DrillScript;
import com.zwzl.drill.mapper.DrillNodeMapper;
import com.zwzl.drill.mapper.DrillScriptMapper;
import com.zwzl.kb.service.KbService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

/**
 * 演练剧本管理（M1，UC-23）：JSON 导入 → 校验 → 草稿 → 发布 / 归档。
 * 同名剧本再次导入时版本号加 1；发布新版本时同名的旧发布版本自动归档，已有演练记录仍按原版本回放。
 */
@Service
public class ScriptAdminService {
    private static final Set<String> DIMS = Set.of("SAFETY", "REPORT");
    private final DrillScriptMapper scriptMapper;
    private final DrillNodeMapper nodeMapper;
    private final ScriptLoader loader;
    private final KbService kb;
    private final ObjectMapper om;
    private final JdbcTemplate jdbc;

    public ScriptAdminService(DrillScriptMapper scriptMapper, DrillNodeMapper nodeMapper, ScriptLoader loader, KbService kb, ObjectMapper om, JdbcTemplate jdbc) {
        this.scriptMapper = scriptMapper; this.nodeMapper = nodeMapper; this.loader = loader; this.kb = kb; this.om = om; this.jdbc = jdbc;
    }

    public List<Map<String, Object>> list() {
        return scriptMapper.selectList(Wrappers.<DrillScript>lambdaQuery().orderByAsc(DrillScript::getTitle).orderByDesc(DrillScript::getVersion)).stream().map(s -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId()); m.put("title", s.getTitle()); m.put("sceneType", s.getSceneType()); m.put("postId", s.getPostId());
            m.put("version", s.getVersion()); m.put("status", s.getStatus()); m.put("passScore", s.getPassScore());
            m.put("maxTotalTurns", s.getMaxTotalTurns()); m.put("nodeCount", loader.nodes(s.getId()).size());
            return m;
        }).toList();
    }

    /** 导出为与导入相同结构的 JSON，便于在已有剧本基础上修改后重新导入 */
    public Map<String, Object> export(long id) {
        DrillScript s = loader.script(id);
        Map<String, Object> script = new LinkedHashMap<>();
        script.put("title", s.getTitle()); script.put("sceneType", s.getSceneType()); script.put("postId", s.getPostId());
        script.put("factCard", read(s.getFactCard())); script.put("rubric", read(s.getRubric()));
        script.put("passScore", s.getPassScore()); script.put("maxTotalTurns", s.getMaxTotalTurns());
        List<Map<String, Object>> nodes = nodeMapper.selectList(Wrappers.<DrillNode>lambdaQuery().eq(DrillNode::getScriptId, id).orderByAsc(DrillNode::getSeq)).stream().map(n -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("seq", n.getSeq()); m.put("title", n.getTitle()); m.put("aiRole", n.getAiRole()); m.put("openingLine", n.getOpeningLine());
            m.put("maxTurns", n.getMaxTurns()); m.put("keyActions", read(n.getKeyActions())); m.put("violations", read(n.getViolations()));
            m.put("fallbackOptions", read(n.getFallbackOptions()));
            return m;
        }).toList();
        return Map.of("script", script, "nodes", nodes, "version", s.getVersion(), "status", s.getStatus());
    }

    @Transactional
    public Map<String, Object> importJson(long userId, JsonNode root) {
        List<String> errors = validate(root);
        if (!errors.isEmpty()) throw new DetailedBizException(ErrorCode.DRILL_SCRIPT_INVALID, String.join("；", errors));
        JsonNode s = root.path("script");
        String title = s.path("title").asText();
        int version = scriptMapper.selectList(Wrappers.<DrillScript>lambdaQuery().eq(DrillScript::getTitle, title))
                .stream().mapToInt(DrillScript::getVersion).max().orElse(0) + 1;
        DrillScript d = new DrillScript();
        d.setTitle(title); d.setSceneType(s.path("sceneType").asText()); d.setPostId(s.path("postId").asLong());
        d.setFactCard(s.path("factCard").toString()); d.setRubric(s.has("rubric") ? s.path("rubric").toString() : null);
        d.setPassScore(BigDecimal.valueOf(s.path("passScore").asDouble(80))); d.setMaxTotalTurns(s.path("maxTotalTurns").asInt(16));
        d.setVersion(version); d.setStatus("DRAFT"); d.setCreateBy(userId);
        scriptMapper.insert(d);
        for (JsonNode n : root.path("nodes")) {
            DrillNode x = new DrillNode();
            x.setScriptId(d.getId()); x.setSeq(n.path("seq").asInt()); x.setTitle(n.path("title").asText()); x.setAiRole(n.path("aiRole").asText());
            x.setOpeningLine(n.path("openingLine").asText()); x.setMaxTurns(n.path("maxTurns").asInt(4));
            x.setKeyActions(n.path("keyActions").toString()); x.setViolations(n.has("violations") ? n.path("violations").toString() : "[]");
            x.setFallbackOptions(n.path("fallbackOptions").toString());
            nodeMapper.insert(x);
        }
        return Map.of("id", d.getId(), "version", version, "status", "DRAFT");
    }

    @Transactional
    public Map<String, Object> publish(long id) {
        DrillScript s = loader.script(id);
        if (!"DRAFT".equals(s.getStatus())) throw new BizException(ErrorCode.DRILL_STATUS_INVALID);
        if (loader.nodes(id).isEmpty()) throw new BizException(ErrorCode.DRILL_SCRIPT_NO_NODES);
        scriptMapper.selectList(Wrappers.<DrillScript>lambdaQuery().eq(DrillScript::getTitle, s.getTitle()).ne(DrillScript::getId, id))
                .forEach(old -> {
                    if ("PUBLISHED".equals(old.getStatus())) { old.setStatus("ARCHIVED"); scriptMapper.updateById(old); }
                    // 未结束的培训计划改为引用新版本（含旧版已被手工归档的情况）；历史演练记录保留原 script_version，回放不受影响
                    jdbc.update("UPDATE plan_drill_script p JOIN training_plan t ON p.plan_id = t.id SET p.script_id = ? WHERE p.script_id = ? AND t.status <> 'FINISHED'", id, old.getId());
                });
        s.setStatus("PUBLISHED"); scriptMapper.updateById(s);
        return Map.of("id", id, "status", "PUBLISHED");
    }

    @Transactional
    public Map<String, Object> archive(long id) {
        DrillScript s = loader.script(id);
        if (!"PUBLISHED".equals(s.getStatus())) throw new BizException(ErrorCode.DRILL_STATUS_INVALID);
        s.setStatus("ARCHIVED"); scriptMapper.updateById(s);
        return Map.of("id", id, "status", "ARCHIVED");
    }

    /** 逐条校验，返回全部错误（为空表示通过） */
    List<String> validate(JsonNode root) {
        List<String> err = new ArrayList<>();
        JsonNode s = root.path("script");
        if (s.path("title").asText().isBlank()) err.add("缺少剧本标题");
        if (s.path("sceneType").asText().isBlank()) err.add("缺少场景类型 sceneType");
        if (!s.path("postId").canConvertToLong() || s.path("postId").asLong() <= 0) err.add("缺少适用岗位 postId");
        if (!s.path("factCard").isObject()) err.add("事实卡 factCard 须为对象");
        double pass = s.path("passScore").asDouble(80);
        if (pass <= 0 || pass > 100) err.add("及格线须在 1～100 之间");
        int total = s.path("maxTotalTurns").asInt(16);
        if (total < 1 || total > 60) err.add("总轮数须在 1～60 之间");
        JsonNode nodes = root.path("nodes");
        if (!nodes.isArray() || nodes.isEmpty()) { err.add("至少需要 1 个剧情节点"); return err; }
        Set<String> codes = new HashSet<>();
        int expectSeq = 1;
        for (JsonNode n : nodes) {
            String at = "节点" + n.path("seq").asText("?");
            if (n.path("seq").asInt() != expectSeq++) err.add(at + "：节点序号须从 1 开始连续");
            if (!List.of("PASSENGER", "DISPATCHER").contains(n.path("aiRole").asText())) err.add(at + "：AI 角色须为 PASSENGER 或 DISPATCHER");
            if (n.path("openingLine").asText().isBlank()) err.add(at + "：缺少开场台词");
            int maxTurns = n.path("maxTurns").asInt(4);
            if (maxTurns < 1 || maxTurns > 10) err.add(at + "：最大轮数须在 1～10 之间");
            Set<String> nodeCodes = new HashSet<>();
            int required = 0;
            for (JsonNode a : n.path("keyActions")) {
                String c = a.path("code").asText();
                if (c.isBlank() || !codes.add(c)) err.add(at + "：动作编码为空或重复（" + c + "）");
                nodeCodes.add(c);
                if (a.path("required").asBoolean(true)) required++;
                if (!DIMS.contains(a.path("dimension").asText())) err.add(at + " " + c + "：维度须为 SAFETY 或 REPORT（处置时效由期望轮次自动计算）");
                if (a.path("weight").asInt() <= 0) err.add(at + " " + c + "：权重须为正数");
                int et = a.path("expectTurn").asInt();
                if (et < 1 || et > maxTurns) err.add(at + " " + c + "：期望轮次须在 1～最大轮数之间");
                checkClause(err, at + " " + c, a.path("clauseCode").asText());
            }
            if (required == 0) err.add(at + "：至少需要 1 个必做动作");
            for (JsonNode v : n.path("violations")) {
                String c = v.path("code").asText();
                if (c.isBlank() || !codes.add(c)) err.add(at + "：违规编码为空或重复（" + c + "）");
                nodeCodes.add(c);
                if (!DIMS.contains(v.path("dimension").asText())) err.add(at + " " + c + "：违规维度须为 SAFETY 或 REPORT");
                int p = v.path("penalty").asInt();
                if (p <= 0 || p > 25) err.add(at + " " + c + "：扣分须在 1～25 之间");
                checkClause(err, at + " " + c, v.path("clauseCode").asText());
            }
            JsonNode opts = n.path("fallbackOptions");
            if (!opts.isArray() || opts.size() < 2) err.add(at + "：剧情树选项至少 2 个（1 个规范项 + 干扰项）");
            else for (JsonNode o : opts) {
                for (String f : List.of("actionCodes", "violationCodes"))
                    for (JsonNode c : o.path(f)) if (!nodeCodes.contains(c.asText())) err.add(at + " 选项" + o.path("id").asText() + "：引用了本节点不存在的编码 " + c.asText());
            }
        }
        return err;
    }

    private void checkClause(List<String> err, String at, String clause) {
        if (clause.isBlank()) err.add(at + "：缺少预案条款编码 clauseCode");
        else if (kb.byClause(clause) == null) err.add(at + "：条款 " + clause + " 不在知识库中");
    }

    private Object read(String json) {
        if (json == null) return null;
        try { return om.readTree(json); } catch (Exception e) { return json; }
    }
}
