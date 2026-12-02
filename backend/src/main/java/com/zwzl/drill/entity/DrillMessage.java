package com.zwzl.drill.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 drill_message */
@Data
@TableName("drill_message")
public class DrillMessage {
    @TableId(type = IdType.AUTO) private Long id;
    private Long recordId;
    private Integer nodeSeq;
    private Integer turnNo;
    private String speaker;
    private String content;
    private String hitActions;
    private Integer latencyMs;
    private LocalDateTime createTime;
}
