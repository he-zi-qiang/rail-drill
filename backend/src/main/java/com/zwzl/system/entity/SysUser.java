package com.zwzl.system.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 sys_user */
@Data
@TableName("sys_user")
public class SysUser {
    @TableId(type = IdType.AUTO) private Long id;
    private String username;
    private String password;
    private String realName;
    private String employeeNo;
    private Long deptId;
    private Long postId;
    private LocalDate entryDate;
    private String phone;
    private Integer status;
    private Integer loginFailCount;
    private LocalDateTime lockUntil;
    private LocalDateTime createTime;
    private Integer deleted;
}
