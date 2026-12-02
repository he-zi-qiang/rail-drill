package com.zwzl.drill;

import com.fasterxml.jackson.databind.JsonNode;
import com.zwzl.common.CurrentUser;
import com.zwzl.common.R;
import com.zwzl.common.auth.RequireRole;
import com.zwzl.drill.service.ScriptAdminService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 演练剧本管理（M1，UC-23，教员） */
@RestController
@RequestMapping("/api/drill/scripts/admin")
@RequireRole({"INSTRUCTOR"})
public class DrillScriptController {
    private final ScriptAdminService service;
    public DrillScriptController(ScriptAdminService service) { this.service = service; }

    /** 培训管理员新建计划时也需要选择剧本，列表对其开放（只读） */
    @RequireRole({"INSTRUCTOR", "TRAIN_ADMIN"})
    @GetMapping
    public R<List<Map<String, Object>>> list() { return R.ok(service.list()); }

    @GetMapping("/{id}/export")
    public R<Map<String, Object>> export(@PathVariable long id) { return R.ok(service.export(id)); }

    @PostMapping("/import")
    public R<Map<String, Object>> importJson(@RequestBody JsonNode body) { return R.ok(service.importJson(CurrentUser.id(), body)); }

    @PutMapping("/{id}/publish")
    public R<Map<String, Object>> publish(@PathVariable long id) { return R.ok(service.publish(id)); }

    @PutMapping("/{id}/archive")
    public R<Map<String, Object>> archive(@PathVariable long id) { return R.ok(service.archive(id)); }
}
