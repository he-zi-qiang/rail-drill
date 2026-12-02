package com.zwzl.question.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 knowledge_point */
@Data
@TableName("knowledge_point")
public class KnowledgePoint {
    @TableId(type = IdType.AUTO) private Long id;
    private Long parentId;
    private String name;
    private String postScope;
    private Integer sort;
}
