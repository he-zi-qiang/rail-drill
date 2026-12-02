package com.zwzl.drill.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zwzl.common.BizException;
import com.zwzl.common.ErrorCode;
import com.zwzl.drill.KeyAction;
import com.zwzl.drill.entity.DrillNode;
import com.zwzl.drill.entity.DrillScript;
import com.zwzl.drill.mapper.DrillNodeMapper;
import com.zwzl.drill.mapper.DrillScriptMapper;
import com.zwzl.drill.model.FallbackOption;
import com.zwzl.drill.model.NodeDef;
import com.zwzl.drill.model.Violation;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/** 读取剧本与节点，把 JSON 列解析为模型对象 */
@Component
public class ScriptLoader {
    private final DrillScriptMapper scriptMapper;
    private final DrillNodeMapper nodeMapper;
    private final ObjectMapper om;

    public ScriptLoader(DrillScriptMapper scriptMapper, DrillNodeMapper nodeMapper, ObjectMapper om) {
        this.scriptMapper = scriptMapper; this.nodeMapper = nodeMapper; this.om = om;
    }

    public DrillScript script(Long id) {
        DrillScript s = scriptMapper.selectById(id);
        if (s == null) throw new BizException(ErrorCode.NOT_FOUND);
        return s;
    }

    public List<DrillScript> published() {
        return scriptMapper.selectList(Wrappers.<DrillScript>lambdaQuery().eq(DrillScript::getStatus, "PUBLISHED").orderByAsc(DrillScript::getId));
    }

    public List<NodeDef> nodes(Long scriptId) {
        return nodeMapper.selectList(Wrappers.<DrillNode>lambdaQuery().eq(DrillNode::getScriptId, scriptId).orderByAsc(DrillNode::getSeq))
                .stream().map(this::toDef).toList();
    }

    @SuppressWarnings("unchecked")
    private NodeDef toDef(DrillNode n) {
        List<Map<String, Object>> acts = read(n.getKeyActions());
        List<Map<String, Object>> vios = read(n.getViolations());
        List<Map<String, Object>> opts = read(n.getFallbackOptions());
        return new NodeDef(n.getSeq(), n.getTitle(), n.getAiRole(), n.getOpeningLine(), n.getMaxTurns(),
                acts.stream().map(a -> new KeyAction((String) a.get("code"), (String) a.get("name"),
                        !Boolean.FALSE.equals(a.get("required")), (String) a.get("dimension"),
                        ((Number) a.get("weight")).intValue(), ((Number) a.get("expectTurn")).intValue(),
                        (String) a.get("clauseCode"), (List<String>) a.getOrDefault("keywords", List.of()))).toList(),
                vios.stream().map(v -> new Violation((String) v.get("code"), (String) v.get("name"),
                        ((Number) v.get("penalty")).intValue(), (String) v.get("dimension"),
                        (List<String>) v.getOrDefault("keywords", List.of()), (String) v.get("clauseCode"))).toList(),
                opts.stream().map(o -> new FallbackOption((String) o.get("id"), (String) o.get("text"),
                        (List<String>) o.getOrDefault("actionCodes", List.of()),
                        (List<String>) o.getOrDefault("violationCodes", List.of()))).toList());
    }

    private List<Map<String, Object>> read(String json) {
        if (json == null || json.isBlank()) return List.of();
        try { return om.readValue(json, new TypeReference<>() {}); }
        catch (Exception e) { throw new IllegalStateException("剧本 JSON 格式错误: " + e.getMessage(), e); }
    }
}
