package com.zwzl.exam.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 exam_record */
@Data
@TableName("exam_record")
public class ExamRecord {
    @TableId(type = IdType.AUTO) private Long id;
    private Long examId;
    private Long userId;
    private String status;
    private LocalDateTime startAt;
    private LocalDateTime deadlineAt;
    private LocalDateTime submitAt;
    private String submitType;
    private Integer switchCount;
    private BigDecimal objectiveScore;
    private BigDecimal subjectiveScore;
    private BigDecimal totalScore;
    private Integer passed;
    private Integer published;
}
