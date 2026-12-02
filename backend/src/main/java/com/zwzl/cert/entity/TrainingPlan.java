package com.zwzl.cert.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 training_plan */
@Data
@TableName("training_plan")
public class TrainingPlan {
    @TableId(type = IdType.AUTO) private Long id;
    private String title;
    private Long postId;
    private LocalDateTime enrollStart;
    private LocalDateTime enrollEnd;
    private String status;
    private Long createBy;
}
