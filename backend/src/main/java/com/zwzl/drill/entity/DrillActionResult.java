package com.zwzl.drill.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.*;

/** 表 drill_action_result */
@Data
@TableName("drill_action_result")
public class DrillActionResult {
    @TableId(type = IdType.AUTO) private Long id;
    private Long recordId;
    private String actionCode;
    private Integer hit;
    private Integer hitTurn;
    private BigDecimal score;
}
