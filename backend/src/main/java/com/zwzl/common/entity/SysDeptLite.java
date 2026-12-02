package com.zwzl.common.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 sys_dept */
@Data
@TableName("sys_dept")
public class SysDeptLite {
    @TableId(type = IdType.AUTO) private Long id;
    private String deptName;
}
