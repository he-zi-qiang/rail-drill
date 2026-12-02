package com.zwzl.kb.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 kb_chunk */
@Data
@TableName("kb_chunk")
public class KbChunk {
    @TableId(type = IdType.AUTO) private Long id;
    private Long docId;
    private String clauseCode;
    private String chapter;
    private String articleNo;
    private Integer pageNo;
    private String content;
    private String sceneTags;
    private LocalDateTime createTime;
}
