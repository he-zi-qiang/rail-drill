package com.zwzl.kb.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.*;

/** 表 kb_qa_log：规章问答日志（UC-15 命中率统计） */
@Data
@TableName("kb_qa_log")
public class KbQaLog {
    @TableId(type = IdType.AUTO) private Long id;
    private Long userId;
    private String question;
    private Integer hit;          // 是否检索到依据 1/0
    private Integer refused;      // 是否拒答 1/0
    private String answerMode;    // AI / RAW / REFUSE
    private Double topScore;      // 最高相关度 0~1
    private String topClause;     // 最相关条款编码，如 YA01-3.1
    private String chunkIds;      // 引用切片 id，逗号分隔
    private Integer feedback;     // 1 有用 / -1 无用 / null 未反馈
    private LocalDateTime feedbackTime;
    private Integer costMs;
    private LocalDateTime createTime;
}
