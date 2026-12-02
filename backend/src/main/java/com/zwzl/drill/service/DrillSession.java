package com.zwzl.drill.service;

import java.util.*;
import java.util.concurrent.locks.ReentrantLock;

/** 一场演练的会话状态（对应 Redis 键 drill:session:{recordId}；V0.5 存内存，第 15 周换 Redis） */
public class DrillSession {
    public int turnNo;                                  // 已完成总轮数
    public int currentSeq = 1;                          // 当前节点
    public int nodeTurn;                                // 当前节点已用轮数
    public boolean finished;                            // 节点走完或总轮数用尽
    public final Map<String, Integer> hitTurn = new LinkedHashMap<>();  // 动作 → 命中时的节点内轮次
    public final List<String> violations = new ArrayList<>();          // 已命中的违规编码
    public final Set<String> seenTurnIds = new HashSet<>();            // drill:turn:{id}:{clientTurnId}
    public final ReentrantLock lock = new ReentrantLock();             // drill:lock:{id}
}
