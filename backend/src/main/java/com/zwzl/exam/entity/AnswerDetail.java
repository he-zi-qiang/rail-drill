package com.zwzl.exam.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 answer_detail */
@Data
@TableName("answer_detail")
public class AnswerDetail {
    @TableId(type = IdType.AUTO) private Long id;
    private Long recordId;
    private Long questionId;
    private Integer sortNo;
    private String optionOrder;
    private String userAnswer;
    private Integer isCorrect;
    private BigDecimal autoScore;
    private BigDecimal aiScore;
    private String aiComment;
    private BigDecimal finalScore;
    private String gradeStatus;
    private String scoreSource;
    private Long reviewerId;
}
