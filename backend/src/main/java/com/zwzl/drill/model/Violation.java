package com.zwzl.drill.model;

import java.util.List;

/** 违规动作（来自 drill_node.violations） */
public record Violation(String code, String name, int penalty, String dimension, List<String> keywords, String clauseCode) {}
