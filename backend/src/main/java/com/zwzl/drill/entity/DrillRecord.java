package com.zwzl.drill.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 drill_record */
@Data
@TableName("drill_record")
public class DrillRecord {
    @TableId(type = IdType.AUTO) private Long id;
    private Long scriptId;
    private Integer scriptVersion;
    private Long userId;
    private Long planId;
    private String purpose;
    private String mode;
    private Integer attemptNo;
    private String status;
    private BigDecimal ruleScore;
    private BigDecimal aiScore;
    private String aiScoreStatus;
    private BigDecimal extraDeduction;
    private BigDecimal finalScore;
    private String dimensionScores;
    private String deductions;
    private Integer fallbackNodeSeq;
    private Long confirmedBy;
    private LocalDateTime confirmedAt;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
}
