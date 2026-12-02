package com.zwzl.question.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 paper */
@Data
@TableName("paper")
public class Paper {
    @TableId(type = IdType.AUTO) private Long id;
    private String title;
    private String composeMode;
    private String ruleJson;
    private BigDecimal totalScore;
    private BigDecimal passScore;
    private Integer durationMin;
    private String status;
}
