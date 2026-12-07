#!/bin/bash
# 采集 Spring Boot 启动条件的完整证据
[ -f /opt/env.sh ] && source /opt/env.sh
cd "$(dirname "$0")/.."

LOGDIR=${LOGDIR:-/root/sb-logs}
mkdir -p $LOGDIR
pkill -f 'boot-app.jar' 2>/dev/null
sleep 2

echo "=== 启动（application.yml 已配置 debug: true 开启条件评估报告）==="
nohup java -jar boot-app/target/boot-app.jar --server.port=18081 > $LOGDIR/startup.log 2>&1 &
echo "pid=$!"

for i in $(seq 1 40); do
  sleep 2
  if curl -s -o /dev/null http://127.0.0.1:18081/actuator/health 2>/dev/null; then
    echo "应用已就绪"
    break
  fi
done

echo ""
echo "############ 1. 启动事件完整时序 ############"
grep -E '启动事件' $LOGDIR/startup.log | grep -v ServletRequestHandled | sed 's/^[0-9:.]* INFO  \[main\] //'

echo ""
echo "############ 2. 环境后置处理器（PropertySource 注入）############"
grep -E 'EnvironmentPostProcessor' $LOGDIR/startup.log

echo ""
echo "############ 3. 上下文初始化器 ############"
grep -E 'ApplicationContextInitializer' $LOGDIR/startup.log

echo ""
echo "############ 4. Bean 定义注册后置处理器 ############"
grep -E 'BeanDefinitionRegistryPostProcessor' $LOGDIR/startup.log

echo ""
echo "############ 5. Bean 工厂后置处理器 ############"
grep -E 'BeanFactoryPostProcessor' $LOGDIR/startup.log | head -8

echo ""
echo "############ 6. Bean 生命周期 ############"
grep -E '生命周期' $LOGDIR/startup.log

echo ""
echo "############ 7. 自动装配 ############"
grep -E '自动装配' $LOGDIR/startup.log

echo ""
echo "############ 8. Runner ############"
grep -E 'ApplicationRunner|CommandLineRunner' $LOGDIR/startup.log

echo ""
echo "############ 9. 启动耗时（ApplicationStartup）############"
grep -E '启动阶段耗时|ms  \|' $LOGDIR/startup.log | head -16

echo ""
echo "############ 10. 启动总耗时 ############"
grep -E 'Started BootApplication' $LOGDIR/startup.log

echo ""
echo "############ 11. 条件评估报告（自定义 Starter 的匹配结果）############"
grep -E 'GreetingAutoConfiguration' $LOGDIR/startup.log | head -6
echo "--- 报告中的 Positive/Negative 摘要 ---"
grep -E 'Positive matches|Negative matches|Unconditional' $LOGDIR/startup.log | head -6

echo ""
echo "############ 12. PropertySource 优先级列表 ############"
curl -s http://127.0.0.1:18081/actuator/env | python3 -c "
import sys, json
try:
    d = json.load(sys.stdin)
    for ps in d.get('propertySources', []):
        print(' -', ps.get('name'))
except Exception as e:
    print('parse error:', e)
" 2>&1 | head -16

echo ""
echo "############ 13. 接口验证 ############"
echo -n "/api/greet      -> "; curl -s "http://127.0.0.1:18081/api/greet?name=SpringBoot"; echo ""
echo -n "/api/container  -> "; curl -s http://127.0.0.1:18081/api/container; echo ""

echo ""
echo "############ 14. Bean 统计 ############"
curl -s http://127.0.0.1:18081/actuator/beans | python3 -c "
import sys, json
try:
    d = json.load(sys.stdin)
    for name, c in d.get('contexts', {}).items():
        beans = c.get('beans', {})
        print('上下文:', name)
        print('Bean 总数:', len(beans))
        ac = [k for k in beans if 'AutoConfiguration' in k]
        print('AutoConfiguration 相关 Bean 数:', len(ac))
        print('含 GreetingService:', 'GreetingService' in str(beans))
except Exception as e:
    print('parse error:', e)
" 2>&1 | head -10
