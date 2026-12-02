package com.zwzl.exam.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 exam */
@Data
@TableName("exam")
public class Exam {
    @TableId(type = IdType.AUTO) private Long id;
    private String title;
    private Long paperId;
    private Long planId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String status;
    private BigDecimal passScore;
    private Integer maxSwitch;
    private Long parentExamId;
    private Long createBy;
}
