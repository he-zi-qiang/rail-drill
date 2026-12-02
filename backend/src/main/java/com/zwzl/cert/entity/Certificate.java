package com.zwzl.cert.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 certificate */
@Data
@TableName("certificate")
public class Certificate {
    @TableId(type = IdType.AUTO) private Long id;
    private String certNo;
    private Long userId;
    private Long postId;
    private Long planId;
    private Long examRecordId;
    private Long drillRecordId;
    private LocalDate issueDate;
    private LocalDate expireDate;
    private String status;
    private String revokeReason;
}
