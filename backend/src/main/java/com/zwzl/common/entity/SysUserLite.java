package com.zwzl.common.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 sys_user */
@Data
@TableName("sys_user")
public class SysUserLite {
    @TableId(type = IdType.AUTO) private Long id;
    private String username;
    private String realName;
    private Long deptId;
    private Long postId;
}
