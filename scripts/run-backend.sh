#!/bin/bash
# 启动后端：自动读取本机 .env.local 中的大模型密钥（该文件不随源码提交）。
# 用法：scripts/run-backend.sh        后台启动，日志写到 backend.log
cd "$(dirname "$0")/.."
[ -f .env.local ] && { set -a; . ./.env.local; set +a; }
# 需要 JDK 21 及以上（本机 JAVA_HOME 可能指向 17）
JAVA="$(/usr/libexec/java_home -v 21+ 2>/dev/null)/bin/java"
pkill -f rail-drill-0.1.0.jar && sleep 1
nohup "$JAVA" -jar backend/target/rail-drill-0.1.0.jar > backend.log 2>&1 &
for i in $(seq 1 60); do curl -s localhost:8080/api/ping >/dev/null && break; sleep 1; done
curl -s localhost:8080/api/ping; echo
[ -n "$DEEPSEEK_API_KEY" ] && echo "已加载 DeepSeek 密钥" || echo "未配置大模型密钥，AI 功能走降级路径"
