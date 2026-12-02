package com.zwzl.ai;

import java.util.Map;

/** AI 调用网关（M8）。业务代码只通过本接口调用大模型 */
public interface AiGateway {
    /** 文本输出 */
    String chat(AiScene scene, String system, String user, Long userId);

    /** JSON 输出，解析为 Map；内容为空或解析失败视为失败并切换下一个模型 */
    Map<String, Object> structured(AiScene scene, String system, String user, Long userId);
}
