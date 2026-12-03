#!/usr/bin/env bash
# SpringbootLibrary2026 启动脚本（依赖与代码分离的 Jar）
set -e
cd "$(dirname "$0")"

if [ ! -f target/SpringbootLibrary2026.jar ]; then
  echo "[ERROR] 未找到 target/SpringbootLibrary2026.jar"
  echo "请先执行：mvn clean package -DskipTests"
  exit 1
fi

echo "启动 SpringbootLibrary2026 ..."
echo "前端页面：http://localhost:8080/app/index.html"
echo "局域网访问：http://<本机IP>:8080/app/index.html"
echo

# 作业四：大模型密钥（不配置也能运行，会自动使用本地语义引擎）
# export LIBRARY_AI_API_KEY=sk-xxxxxxxxxxxxxxxx
if [ -z "$LIBRARY_AI_API_KEY" ]; then
  echo "[提示] 未设置 LIBRARY_AI_API_KEY，AI 功能将使用本地语义引擎"
else
  echo "[提示] 已设置 LIBRARY_AI_API_KEY，AI 功能将调用大模型"
fi
echo

exec java -Dfile.encoding=UTF-8 -jar target/SpringbootLibrary2026.jar