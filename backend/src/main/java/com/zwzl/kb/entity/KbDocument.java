package com.zwzl.kb.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 kb_document */
@Data
@TableName("kb_document")
public class KbDocument {
    @TableId(type = IdType.AUTO) private Long id;
    private String docCode;
    private String title;
    private String docType;
    private Integer isSimulated;
    private String filePath;
    private String parseStatus;
    private Integer chunkCount;
    private Long uploadedBy;
    private LocalDateTime createTime;
}
