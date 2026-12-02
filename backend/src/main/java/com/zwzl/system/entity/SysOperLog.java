package com.zwzl.system.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 sys_oper_log */
@Data
@TableName("sys_oper_log")
public class SysOperLog {
    @TableId(type = IdType.AUTO) private Long id;
    private Long userId;
    private String module;
    private String action;
    private String requestUri;
    private String paramsDigest;
    private Integer result;
    private Integer costMs;
    private LocalDateTime createTime;
}
