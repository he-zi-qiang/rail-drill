package com.zwzl.ai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 ai_call_log */
@Data
@TableName("ai_call_log")
public class AiCallLog {
    @TableId(type = IdType.AUTO) private Long id;
    private String sceneCode;
    private Long userId;
    private String provider;
    private String model;
    private Integer promptTokens;
    private Integer completionTokens;
    private Integer latencyMs;
    private String status;
    private Integer fallbackLevel;
    private String requestDigest;
    private String responseDigest;
    private LocalDateTime createTime;
}
