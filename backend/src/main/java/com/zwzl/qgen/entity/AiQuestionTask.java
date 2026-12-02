package com.zwzl.qgen.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 ai_question_task */
@Data
@TableName("ai_question_task")
public class AiQuestionTask {
    @TableId(type = IdType.AUTO) private Long id;
    private Long kpId;
    @TableField("q_type") private String qType;
    private Integer count;
    private Integer difficulty;
    private String status;
    private Integer progress;
    private Integer generatedCount;
    private Integer passedCount;
    private String errorMsg;
    private Long createdBy;
    private LocalDateTime createTime;
}
