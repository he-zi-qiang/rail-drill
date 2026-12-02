package com.zwzl.drill.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 drill_node */
@Data
@TableName("drill_node")
public class DrillNode {
    @TableId(type = IdType.AUTO) private Long id;
    private Long scriptId;
    private Integer seq;
    private String title;
    private String aiRole;
    private String openingLine;
    private String keyActions;
    private String violations;
    private String fallbackOptions;
    private Integer maxTurns;
}
