package com.zwzl.question.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 question */
@Data
@TableName("question")
@com.fasterxml.jackson.annotation.JsonIgnoreProperties({"qtype"}) // 去掉 Lombok getter 推导出的重复属性，只保留 qType
public class Question {
    @TableId(type = IdType.AUTO) private Long id;
    // Lombok 生成 getQType，Jackson 默认会序列化成 qtype，这里固定为 qType 与前端一致
    @com.fasterxml.jackson.annotation.JsonProperty("qType")
    @TableField("q_type") private String qType;
    private String stem;
    private String options;
    private String answer;
    private String analysis;
    private String scorePoints;
    private Integer difficulty;
    private Long kpId;
    private String source;
    private Long sourceChunkId;
    private String sourceQuote;
    private String reviewStatus;
    private String rejectReason;
    private Long taskId;
    private Long createdBy;
    private LocalDateTime createTime;
    private Integer deleted;
}
