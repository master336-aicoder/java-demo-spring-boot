# java-demo-spring-boot

Spring Boot 启动原理深度实践：可运行示例 + 深度技术博客。

配套博客：**[docs/spring-boot-principles.md](docs/spring-boot-principles.md)**

---

## 一、工程简介

本工程是一个**零外部依赖**（不需要数据库/Redis/Nacos）的 Spring Boot 启动流程演示项目，
把 Spring Boot 启动的每一个关键环节都做成**可观测、可验证**的代码：

- 启动事件全时序（9 个关键节点）
- 各类启动扩展点（EnvironmentPostProcessor / ApplicationContextInitializer / BDRPP / BFPP / BPP / Runner）
- Bean 完整生命周期（8 步）
- 自定义 Starter 的自动装配全链路
- 启动耗时采集（ApplicationStartup）
- 配置加载优先级（PropertySource 顺序）

### 技术栈

| 组件 | 版本 |
|---|---|
| JDK | 21.0.2 |
| Spring Boot | 3.2.12 |
| Spring Framework | 6.1.15 |
| Tomcat | 10.1.33（内嵌） |
| Maven | 3.9.9 |

### 验证环境

```
OS   : Kylin Linux Advanced Server V10 (Lance), x86_64, kernel 4.19.90
JDK  : OpenJDK 21.0.2
Maven: Apache Maven 3.9.9
```

---

## 二、快速开始

```bash
# 1. 构建
mvn clean package

# 2. 运行（条件评估报告已在 application.yml 中通过 debug: true 开启）
java -jar boot-app/target/boot-app.jar --server.port=18081

# 3. 验证
curl "http://127.0.0.1:18081/api/greet?name=SpringBoot"
curl "http://127.0.0.1:18081/api/container"
curl "http://127.0.0.1:18081/actuator/env"
curl "http://127.0.0.1:18081/actuator/beans"
```

或使用脚本：

```bash
bash scripts/start.sh          # 启动并等待就绪
bash scripts/verify.sh         # 14 项能力验证
```

### 端口

| 端口 | 进程 | 说明 |
|---|---|---|
| 18081 | boot-app | 演示应用 |

---

## 三、演示的能力清单

`scripts/verify.sh` 覆盖以下 14 项能力，全部为服务器实测结果（见 `docs/evidence.txt`）：

| # | 能力 | 实测结果 |
|---|---|---|
| 1 | 启动事件完整时序 | 9 个事件按序输出，含各阶段耗时 |
| 2 | EnvironmentPostProcessor | 注入的 PropertySource 出现在 actuator/env 列表第 2 位 |
| 3 | ApplicationContextInitializer | 容器创建时 Bean 定义数=5 |
| 4 | BeanDefinitionRegistryPostProcessor | 阶段1: 286→287；阶段2: 自动配置已注册 |
| 5 | BeanFactoryPostProcessor | Bean 定义总数 287，识别并修改懒加载 Bean |
| 6 | Bean 生命周期 | 实例化→属性填充→Aware→@PostConstruct 全部可观测 |
| 7 | 自动装配 | GreetingService 创建，配置来自 application-dev.yml |
| 8 | Runner | ApplicationRunner/CommandLineRunner 均执行 |
| 9 | 启动耗时 | refresh 2566ms、config-classes.parse 926ms 等 15 项 |
| 10 | 启动总耗时 | 约 3.2 秒 |
| 11 | 条件评估报告 | GreetingAutoConfiguration matched |
| 12 | PropertySource 优先级 | 9 个数据源顺序清晰可见 |
| 13 | 接口验证 | /api/greet、/api/container 返回正确 |
| 14 | Bean 统计 | 276 个 Bean，75 个 AutoConfiguration |

---

## 四、博客要点速览

- **run() 的九步骨架**：`prepareEnvironment` → `createApplicationContext` → `prepareContext`
  → `refresh` → `afterRefresh` → `callRunners` → `ready`
- **8 个启动事件**的语义与业务代码的正确挂载点（`ApplicationReadyEvent`）
- **refresh() 十二步**与 Spring Boot 的对应关系（第 5 步是自动装配战场）
- **Bean 八步生命周期**，构造器为什么拿不到注入依赖，`@PostConstruct` 为何能访问 Environment
- **自动装配全链路**：3.x 的 `AutoConfiguration.imports` 变更、条件注解速查、
  `@ConditionalOnMissingBean` 的"给用户留覆盖"语义
- **配置优先级**完整链路与实测 PropertySource 顺序
- **自定义 Starter** 的正确写法与 4 个必知要点
- **启动性能**：ApplicationStartup 采集与生产优化手段
- **扩展点全景**与选型原则（能用更晚的，就不要用更早的）
- **11 个真实踩坑**（附服务器真实报错）

---

## 五、文档

| 文件 | 说明 |
|---|---|
| `docs/spring-boot-principles.md` | 深度技术博客 |
| `docs/evidence.txt` | 14 项能力的服务器实测输出 |
| `docs/startup.log` | 完整启动日志（含条件评估报告） |
| `images/` | 博客配图（6 张 PNG） |

---

## 六、仓库地址

```
https://pa.master336.cn:3080/share/java-demo-spring-boot.git
```
