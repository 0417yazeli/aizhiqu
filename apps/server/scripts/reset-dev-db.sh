#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."

if lsof -nP -iTCP:8080 -sTCP:LISTEN >/dev/null 2>&1; then
  echo "请先停止正在运行的服务端（端口 8080），再重置开发数据库。" >&2
  exit 1
fi

rm -f data/zhiqu.mv.db data/zhiqu.trace.db
echo "开发数据库已清空；下次启动服务端会重新执行 Flyway 种子数据。"
