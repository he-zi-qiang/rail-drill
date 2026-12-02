package com.zwzl.system.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 sys_role */
@Data
@TableName("sys_role")
public class SysRole {
    @TableId(type = IdType.AUTO) private Long id;
    private String roleCode;
    private String roleName;
    private String dataScope;
    private Integer status;
}
