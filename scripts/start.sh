#!/bin/bash
# 启动 Spring Boot 演示应用并等待就绪
[ -f /opt/env.sh ] && source /opt/env.sh
cd "$(dirname "$0")/.."

LOGDIR=${LOGDIR:-/root/sb-logs}
PORT=${PORT:-18081}
mkdir -p "$LOGDIR"

pkill -f 'boot-app.jar' 2>/dev/null
sleep 2

echo "=== 启动 boot-app（端口 $PORT）==="
nohup java -jar boot-app/target/boot-app.jar --server.port=$PORT > "$LOGDIR/startup.log" 2>&1 &
echo "pid=$!"

for i in $(seq 1 40); do
  sleep 2
  if curl -s -o /dev/null "http://127.0.0.1:$PORT/actuator/health" 2>/dev/null; then
    echo "应用已就绪（耗时约 $((i*2)) 秒）"
    echo "日志: $LOGDIR/startup.log"
    exit 0
  fi
done

echo "启动超时，请检查 $LOGDIR/startup.log"
tail -20 "$LOGDIR/startup.log"
exit 1
