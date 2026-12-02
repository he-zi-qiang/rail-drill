package com.zwzl.drill.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 drill_script */
@Data
@TableName("drill_script")
public class DrillScript {
    @TableId(type = IdType.AUTO) private Long id;
    private String title;
    private String sceneType;
    private Long postId;
    private String factCard;
    private String rubric;
    private BigDecimal passScore;
    private Integer maxTotalTurns;
    private Integer version;
    private String status;
    private Long createBy;
}
