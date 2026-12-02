#!/bin/bash
# 开发用数据库：在项目目录 .devdb 下启动独立的 MariaDB/MySQL 实例（端口 3407，root 无密码），不影响本机已有数据库。
# 用法：scripts/dev-db.sh start | init | stop
set -e
ROOT="$(cd "$(dirname "$0")/.." && pwd)"; D="$ROOT/.devdb"; SOCK=/tmp/rail-drill-devdb.sock
case "$1" in
  start)
    if [ ! -d "$D/data" ]; then mkdir -p "$D/data"; mariadb-install-db --datadir="$D/data" --auth-root-authentication-method=normal >"$D/install.log" 2>&1; fi
    (mysqld --datadir="$D/data" --port=3407 --bind-address=127.0.0.1 --socket=$SOCK --pid-file="$D/db.pid" >"$D/db.log" 2>&1 &)
    for i in $(seq 1 30); do [ -S $SOCK ] && break; sleep 1; done; echo "dev db started on 127.0.0.1:3407";;
  init)
    # MariaDB 不支持 ngram 解析器，开发库去掉该子句；正式环境 MySQL 8.4 使用原脚本
    sed 's/ WITH PARSER ngram//' "$ROOT/sql/schema.sql" | mysql --default-character-set=utf8mb4 -uroot -S $SOCK
    mysql --default-character-set=utf8mb4 -uroot -S $SOCK rail_drill < "$ROOT/sql/seed.sql"; echo "schema + seed loaded";;
  stop) mysqladmin -uroot -S $SOCK shutdown && echo "dev db stopped";;
  *) echo "usage: $0 start|init|stop"; exit 1;;
esac
