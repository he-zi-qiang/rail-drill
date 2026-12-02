package com.zwzl.common.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 sys_post */
@Data
@TableName("sys_post")
public class SysPostLite {
    @TableId(type = IdType.AUTO) private Long id;
    private String postCode;
    private String postName;
    private Integer certValidMonths;
    private BigDecimal examPassScore;
    private BigDecimal drillPassScore;
}
