#!/bin/bash
# 一键回归测试：单元测试 + 5 套端到端测试。每套测试前重置开发库并重启后端；
# AI 链路测试使用本地模拟模型（scripts/mock_llm.py），不消耗真实额度。
# 结束后重置演示数据，并用 scripts/run-backend.sh 以真实密钥重新启动后端。
# 用法：scripts/test-all.sh          前提：scripts/dev-db.sh start 已启动开发库
cd "$(dirname "$0")/.."
JAVA_HOME="$(/usr/libexec/java_home -v 21+)"; export JAVA_HOME
SOCK=/tmp/rail-drill-devdb.sock
LOG=backend-test.log
FAIL=0

reset_db() {
  mysql -uroot -S $SOCK -e "DROP DATABASE IF EXISTS rail_drill" && scripts/dev-db.sh init >/dev/null
}

start_backend() {  # $1 = mock 时接本地模拟模型，否则不配置密钥（走降级路径）
  pkill -f rail-drill-0.1.0.jar; sleep 1
  reset_db
  if [ "$1" = mock ]; then
    env DEEPSEEK_BASE_URL=http://127.0.0.1:9099 DEEPSEEK_API_KEY=test DASHSCOPE_BASE_URL=http://127.0.0.1:9099 DASHSCOPE_API_KEY=test \
      nohup "$JAVA_HOME/bin/java" -jar backend/target/rail-drill-0.1.0.jar > $LOG 2>&1 &
  else
    env -u DEEPSEEK_API_KEY -u DASHSCOPE_API_KEY nohup "$JAVA_HOME/bin/java" -jar backend/target/rail-drill-0.1.0.jar > $LOG 2>&1 &
  fi
  # 等后端启动且演示密码写入完成（避免登录失败计数触发锁定）
  for i in $(seq 1 90); do
    curl -s localhost:8080/api/ping >/dev/null && \
      [ "$(mysql -uroot -S $SOCK -N rail_drill -e "select count(*) from sys_user where password like 'TO_BE%'")" = 0 ] && return 0
    sleep 1
  done
  echo "后端启动超时，见 $LOG"; exit 1
}

run() {  # $1 名称 $2 脚本
  out=$(python3 "$2" 2>&1); echo "$out" | grep -E "^FAIL|Traceback|Error" | head -20
  line=$(echo "$out" | grep -E "passed, [0-9]+ failed" | tail -1)
  echo "【$1】${line:-未输出结果}"
  echo "$line" | grep -q " 0 failed" || FAIL=1
}

echo "== 编译打包并运行单元测试"; (cd backend && mvn -q package >/dev/null 2>&1) && echo "【单元测试】通过（已重新打包）" || { echo "【单元测试】失败"; FAIL=1; }
start_backend;      run 演练与资格证 scripts/e2e_m1m2.py
start_backend;      run 题库组卷与考试 scripts/e2e_m6m7.py
start_backend;      run 第15周新增功能 scripts/e2e_step3.py
pgrep -f mock_llm.py >/dev/null || { nohup python3 scripts/mock_llm.py >/dev/null 2>&1 & disown; sleep 1; }
start_backend mock; run AI链路（模拟模型） scripts/e2e_ai.py
start_backend mock; run 演练与资格证模块测试（按功能） scripts/e2e_module.py
pkill -f mock_llm.py
pkill -f rail-drill-0.1.0.jar; sleep 1; reset_db; scripts/run-backend.sh >/dev/null
[ $FAIL = 0 ] && echo "全部通过；演示数据已重置，后端已用真实密钥重启" || { echo "有测试失败"; exit 1; }
