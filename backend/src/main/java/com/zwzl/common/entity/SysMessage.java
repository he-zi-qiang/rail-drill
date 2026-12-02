package com.zwzl.common.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 sys_message */
@Data
@TableName("sys_message")
public class SysMessage {
    @TableId(type = IdType.AUTO) private Long id;
    private Long receiverId;
    private String bizType;
    private Long bizId;
    private String title;
    private String content;
    private Integer readFlag;
    private LocalDateTime createTime;
}
