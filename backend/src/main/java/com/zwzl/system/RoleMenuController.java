package com.zwzl.system;

import com.fasterxml.jackson.databind.JsonNode;
import com.zwzl.common.BizException;
import com.zwzl.common.CurrentUser;
import com.zwzl.common.ErrorCode;
import com.zwzl.common.R;
import com.zwzl.common.auth.RequireRole;
import com.zwzl.system.service.MenuService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/** 角色与权限配置（M3 UC-04，系统管理员） */
@RestController
@RequestMapping("/api/system")
@RequireRole("ADMIN")
public class RoleMenuController {
    private final MenuService service;
    public RoleMenuController(MenuService service) { this.service = service; }

    record RoleReq(@Pattern(regexp = "ALL|DEPT|SELF") String dataScope, @Min(0) @Max(1) Integer status) {}

    @GetMapping("/roles")
    public R<List<Map<String, Object>>> roles() { return R.ok(service.roles()); }

    @PutMapping("/roles/{id}")
    public R<Void> update(@PathVariable long id, @Valid @RequestBody RoleReq req) {
        service.updateRole(id, req.dataScope(), req.status());
        return R.ok(null);
    }

    @GetMapping("/menus")
    public R<List<Map<String, Object>>> menus() { return R.ok(service.menuTree()); }

    @GetMapping("/roles/{id}/menus")
    public R<List<Long>> roleMenus(@PathVariable long id) { return R.ok(service.roleMenuIds(id)); }

    /** 请求体可以是 [1,2,3] 或 {"menuIds":[1,2,3]} */
    @PutMapping("/roles/{id}/menus")
    public R<Map<String, Object>> assign(@PathVariable long id, @RequestBody JsonNode body) {
        JsonNode arr = body != null && body.isObject() ? body.get("menuIds") : body;
        if (arr == null || !arr.isArray()) throw new BizException(ErrorCode.PARAM_INVALID);
        List<Long> ids = new ArrayList<>();
        for (JsonNode n : arr) {
            if (!n.canConvertToLong() && !(n.isTextual() && n.asText().matches("\\d+"))) throw new BizException(ErrorCode.PARAM_INVALID);
            ids.add(n.asLong());
        }
        return R.ok(Map.of("count", service.assignMenus(id, ids)));
    }

    /** 当前登录用户的菜单（所有角色可调用），结构同前端 mock/menus.js 的 roleMenus[role] */
    @GetMapping("/my-menus")
    @RequireRole({"ADMIN", "TRAIN_ADMIN", "INSTRUCTOR", "STUDENT", "DEPT_LEADER"})
    public R<List<Map<String, Object>>> myMenus() { return R.ok(service.userMenus(CurrentUser.id())); }
}
