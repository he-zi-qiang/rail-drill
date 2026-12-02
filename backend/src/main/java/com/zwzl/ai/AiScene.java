package com.zwzl.ai;

import java.util.List;

/** AI 场景配置（M8）：模型链（主 → 备）、温度、超时、是否 JSON 输出 */
public enum AiScene {
    DRILL_ACTION(List.of("deepseek-flash", "qwen-flash"), 0.0, 5, true),
    DRILL_ROLE(List.of("deepseek-flash", "qwen-plus"), 0.7, 10, false),
    DRILL_SCORE(List.of("deepseek-flash", "qwen-plus"), 0.0, 30, true),
    KB_QA(List.of("deepseek-flash", "qwen-plus"), 0.2, 20, false),
    QGEN(List.of("deepseek-flash", "qwen-plus"), 0.3, 60, true),
    GRADE_SUBJ(List.of("deepseek-flash", "qwen-plus"), 0.0, 20, true);

    public final List<String> chain;
    public final double temperature;
    public final int timeoutSeconds;
    public final boolean json;

    AiScene(List<String> chain, double temperature, int timeoutSeconds, boolean json) {
        this.chain = chain; this.temperature = temperature; this.timeoutSeconds = timeoutSeconds; this.json = json;
    }
}
