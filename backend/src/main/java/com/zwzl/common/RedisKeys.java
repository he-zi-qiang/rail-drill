package com.zwzl.common;

import java.time.Duration;

/**
 * Redis key 设计（规划文档 9.6 表 9-12；W10 刘冠泽定稿、何梓强落入骨架）。
 * <p>Redis 只存过程数据，以 MySQL 为准；AOF everysec，内存策略 noeviction（deploy/docker-compose.yml）。
 * 所有 key 必须经本类的方法拼接，禁止在业务代码里手写字符串。</p>
 *
 * <table>
 *   <caption>key 一览</caption>
 *   <tr><th>key</th><th>类型</th><th>用途</th><th>TTL</th><th>负责人</th></tr>
 *   <tr><td>exam:ans:{recordId}</td><td>HASH</td><td>答案暂存，每 60 秒落库</td><td>考试时长 + 1 小时</td><td>刘冠泽</td></tr>
 *   <tr><td>exam:deadline</td><td>ZSET</td><td>按截止时间戳排序，每 30 秒扫描自动交卷</td><td>无</td><td>刘冠泽</td></tr>
 *   <tr><td>exam:submit:lock:{recordId}</td><td>STRING</td><td>交卷幂等</td><td>60 秒</td><td>刘冠泽</td></tr>
 *   <tr><td>drill:session:{recordId}</td><td>HASH</td><td>当前节点、turnNo、本节点轮次、已命中动作、模式</td><td>2 小时</td><td>何梓强</td></tr>
 *   <tr><td>drill:turn:{recordId}:{clientTurnId}</td><td>STRING</td><td>每轮幂等</td><td>10 分钟</td><td>何梓强</td></tr>
 *   <tr><td>drill:lock:{recordId}</td><td>STRING</td><td>串行处理，冲突返回 409</td><td>60 秒</td><td>何梓强</td></tr>
 *   <tr><td>ai:cb:{provider}</td><td>STRING 计数</td><td>连续失败 3 次后熔断 60 秒</td><td>60 秒</td><td>刘冠泽</td></tr>
 *   <tr><td>ai:rl:{userId}:{scene}</td><td>STRING 计数</td><td>限流，超限返回 429</td><td>60 秒</td><td>刘冠泽</td></tr>
 *   <tr><td>satoken:*</td><td>—</td><td>Sa-Token 会话（sa-token-redis-template 自动维护）</td><td>按配置</td><td>李奇航</td></tr>
 * </table>
 */
public final class RedisKeys {

    private RedisKeys() {
    }

    // ========================= M7 在线考试（刘冠泽）=========================

    /** HASH，答案暂存：field=questionId，value=答案原文；AnswerFlushJob 每 60 秒落库，交卷时全量写入 */
    public static final String EXAM_ANS = "exam:ans:%d";
    /** exam:ans 的 TTL = 考试时长 + 该附加时长（1 小时） */
    public static final Duration EXAM_ANS_EXTRA_TTL = Duration.ofHours(1);

    /** ZSET，自动交卷队列：member=recordId，score=deadline_at 毫秒时间戳；无 TTL，AutoSubmitJob 每 30 秒扫描 */
    public static final String EXAM_DEADLINE = "exam:deadline";
    /** 自动交卷扫描周期 */
    public static final Duration EXAM_DEADLINE_SCAN_INTERVAL = Duration.ofSeconds(30);
    /** 答案落库周期 */
    public static final Duration EXAM_ANS_FLUSH_INTERVAL = Duration.ofSeconds(60);

    /** STRING，交卷幂等锁：SETNX，ZSET 扫描与 MySQL 兜底扫描共用 */
    public static final String EXAM_SUBMIT_LOCK = "exam:submit:lock:%d";
    public static final Duration EXAM_SUBMIT_LOCK_TTL = Duration.ofSeconds(60);

    // ========================= M1 情景演练（何梓强）=========================

    /** HASH，演练会话，字段见 {@link DrillSessionField}；先写 drill_message 再更新会话，丢失时据此重建 */
    public static final String DRILL_SESSION = "drill:session:%d";
    public static final Duration DRILL_SESSION_TTL = Duration.ofHours(2);

    /** STRING，每轮幂等：SETNX drill:turn:{recordId}:{clientTurnId}，重复返回 40903 */
    public static final String DRILL_TURN = "drill:turn:%d:%s";
    public static final Duration DRILL_TURN_TTL = Duration.ofMinutes(10);

    /** STRING，串行锁：SETNX 失败返回 40901（409）；finally 释放，TTL 兜底 */
    public static final String DRILL_LOCK = "drill:lock:%d";
    public static final Duration DRILL_LOCK_TTL = Duration.ofSeconds(60);

    // ========================= M8 AI 网关（刘冠泽）=========================

    /** STRING 计数，熔断：失败 INCR（首次设 60 秒过期），成功即删除；计数达阈值则 60 秒内跳过该 provider */
    public static final String AI_CB = "ai:cb:%s";
    public static final Duration AI_CB_TTL = Duration.ofSeconds(60);
    /** 熔断阈值：连续失败 3 次 */
    public static final int AI_CB_THRESHOLD = 3;

    /** STRING 计数，按用户按场景限流：INCR（首次设 60 秒过期），超限返回 60002（429） */
    public static final String AI_RL = "ai:rl:%d:%s";
    public static final Duration AI_RL_TTL = Duration.ofSeconds(60);
    /** KB_QA 每用户每分钟上限（其余场景见 application.yml app.ai.scenes.*.rate-limit-per-minute） */
    public static final int AI_RL_KB_QA_PER_MINUTE = 20;

    // ========================= M3 Sa-Token（李奇航）=========================

    /** Sa-Token 会话前缀（由 sa-token-redis-template 维护，业务代码不直接读写） */
    public static final String SATOKEN_PREFIX = "satoken:";

    // ========================= 拼接方法 =========================

    public static String examAns(long recordId) {
        return EXAM_ANS.formatted(recordId);
    }

    /** exam:ans 的过期时间：考试时长 + 1 小时 */
    public static Duration examAnsTtl(int durationMin) {
        return Duration.ofMinutes(durationMin).plus(EXAM_ANS_EXTRA_TTL);
    }

    public static String examDeadline() {
        return EXAM_DEADLINE;
    }

    public static String examSubmitLock(long recordId) {
        return EXAM_SUBMIT_LOCK.formatted(recordId);
    }

    public static String drillSession(long recordId) {
        return DRILL_SESSION.formatted(recordId);
    }

    public static String drillTurn(long recordId, String clientTurnId) {
        return DRILL_TURN.formatted(recordId, clientTurnId);
    }

    public static String drillLock(long recordId) {
        return DRILL_LOCK.formatted(recordId);
    }

    /** @param provider deepseek 或 bailian（与 app.ai.providers 的键一致） */
    public static String aiCircuitBreaker(String provider) {
        return AI_CB.formatted(provider);
    }

    /** @param scene 场景编码，如 KB_QA */
    public static String aiRateLimit(long userId, String scene) {
        return AI_RL.formatted(userId, scene);
    }

    /** drill:session HASH 的字段名（规划文档表 9-12：当前节点、turnNo、本节点轮次、已命中动作、模式） */
    public static final class DrillSessionField {
        private DrillSessionField() {
        }

        /** 当前节点序号 seq */
        public static final String NODE_SEQ = "nodeSeq";
        /** 全程轮次号，下一轮须为 turnNo + 1 */
        public static final String TURN_NO = "turnNo";
        /** 本节点已用轮次 */
        public static final String NODE_TURN = "nodeTurn";
        /** 已命中动作，JSON：{"A01":1,"A03":2}（值为命中时的节点内轮次） */
        public static final String HIT_ACTIONS = "hitActions";
        /** 模式 AI / TREE */
        public static final String MODE = "mode";
    }
}
