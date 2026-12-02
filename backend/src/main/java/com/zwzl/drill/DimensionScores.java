package com.zwzl.drill;

/** 规则分三个维度，各 25 分，合计 75 分 */
public record DimensionScores(double safety, double report, double timeliness) {
    public double ruleScore() { return safety + report + timeliness; }
}
