package com.zwzl.common.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 score_adjust_log */
@Data
@TableName("score_adjust_log")
public class ScoreAdjustLog {
    @TableId(type = IdType.AUTO) private Long id;
    private String bizType;
    private Long bizId;
    private BigDecimal oldScore;
    private BigDecimal newScore;
    private String reason;
    private Long operatorId;
    private LocalDateTime createTime;
}
