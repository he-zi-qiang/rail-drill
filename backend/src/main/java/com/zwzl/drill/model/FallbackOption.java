package com.zwzl.drill.model;

import java.util.List;

/** 剧情树选项（来自 drill_node.fallback_options） */
public record FallbackOption(String id, String text, List<String> actionCodes, List<String> violationCodes) {}
