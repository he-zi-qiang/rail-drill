package com.zwzl.cert.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 training_enroll */
@Data
@TableName("training_enroll")
public class TrainingEnroll {
    @TableId(type = IdType.AUTO) private Long id;
    private Long planId;
    private Long userId;
    private String status;
    private Long approverId;
    private String rejectReason;
    private LocalDateTime createTime;
}
