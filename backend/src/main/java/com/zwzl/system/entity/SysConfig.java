package com.zwzl.system.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 sys_config */
@Data
@TableName("sys_config")
public class SysConfig {
    @TableId(type = IdType.AUTO) private Long id;
    private String configKey;
    private String configValue;
    private String remark;
}
