package com.zwzl.system;

import com.zwzl.common.R;
import com.zwzl.common.auth.RequireRole;
import com.zwzl.system.service.DeptPostService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;

/**
 * 部门与岗位管理（M3 UC-05，系统管理员）。
 * 部门平铺列表 GET /api/system/depts 仍由 UserController 提供（用户管理下拉用），本类用 /depts/tree 及 /depts/{id} 等不冲突的路径。
 */
@RestController
@RequestMapping("/api/system")
@RequireRole("ADMIN")
public class DeptPostController {
    private final DeptPostService service;
    public DeptPostController(DeptPostService service) { this.service = service; }

    record DeptReq(@NotNull @Min(0) Long parentId, @NotBlank @Size(max = 64) String deptName,
                   @NotBlank @Pattern(regexp = "COMPANY|LINE_CENTER|STATION") String deptType, Long leaderUserId, Integer sort) {}

    record PostReq(@NotBlank @Size(max = 32) String postName, @NotNull @Min(1) @Max(120) Integer certValidMonths,
                   @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal examPassScore,
                   @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal drillPassScore) {}

    /** 部门树（各角色可读，便于其他页面选择部门） */
    @GetMapping("/depts/tree")
    @RequireRole({"ADMIN", "TRAIN_ADMIN", "INSTRUCTOR", "STUDENT", "DEPT_LEADER"})
    public R<List<Map<String, Object>>> tree() { return R.ok(service.deptTree()); }

    @PostMapping("/depts")
    public R<Map<String, Object>> create(@Valid @RequestBody DeptReq r) {
        long id = service.createDept(r.parentId(), r.deptName().trim(), r.deptType(), r.leaderUserId(), r.sort() == null ? 0 : r.sort());
        return R.ok(Map.of("id", id));
    }

    @PutMapping("/depts/{id}")
    public R<Void> update(@PathVariable long id, @Valid @RequestBody DeptReq r) {
        service.updateDept(id, r.parentId(), r.deptName().trim(), r.deptType(), r.leaderUserId(), r.sort() == null ? 0 : r.sort());
        return R.ok(null);
    }

    @DeleteMapping("/depts/{id}")
    public R<Void> delete(@PathVariable long id) {
        service.deleteDept(id);
        return R.ok(null);
    }

    /** 岗位列表（各角色可读） */
    @GetMapping("/posts")
    @RequireRole({"ADMIN", "TRAIN_ADMIN", "INSTRUCTOR", "STUDENT", "DEPT_LEADER"})
    public R<List<Map<String, Object>>> posts() { return R.ok(service.posts()); }

    @PutMapping("/posts/{id}")
    public R<Void> updatePost(@PathVariable long id, @Valid @RequestBody PostReq r) {
        service.updatePost(id, r.postName().trim(), r.certValidMonths(), r.examPassScore(), r.drillPassScore());
        return R.ok(null);
    }
}
