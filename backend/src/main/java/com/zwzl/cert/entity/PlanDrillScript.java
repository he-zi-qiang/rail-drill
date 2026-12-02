package com.zwzl.cert.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** 表 plan_drill_script（复合主键 plan_id + script_id） */
@Data
@TableName("plan_drill_script")
public class PlanDrillScript {
    private Long planId;
    private Long scriptId;
    private String purpose;
}
