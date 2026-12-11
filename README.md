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

---

# 关于作者

> 源码猿（master336）—— 一个把「踩过的坑」写成「别人脚下的路」的技术作者。

## 一句话介绍

**源码猿（master336）**，现就职于**某公司**，担任**高级技术架构师 / 产品售前专家**（腾讯云开发者社区认证）。长期深耕 Java 后端与分布式架构，近年将主要精力投向 **AI Agent、大模型私有化部署与工程化落地**，坚持用「能跑通、可复现、讲原理」的标准写每一篇文章。

## 身份与平台

| 平台 | 主页 | 身份 / 荣誉 |
| --- | --- | --- |
| CSDN 博客 | [master336.blog.csdn.net](https://master336.blog.csdn.net) | 人工智能领域**新星创作者**，原力等级 **298**，累计获赞 **461** 次、评论 **86** 条 |
| 腾讯云开发者社区 | [cloud.tencent.com/developer/user/1558800](https://cloud.tencent.com/developer/user/1558800) | 认证作者 · 某公司｜高级技术架构师、产品售前专家 |

## 技术视野

作者的写作版图横跨「从底层到应用、从传统工程到 AI 原生」的完整链路：

- **后端与架构**：Java、Spring / SpringBoot / SpringCloud、微服务架构、Maven
- **数据与存储**：MySQL、Redis、PostgreSQL、Greenplum、GaussDB、ETL 与大数据处理
- **运维与基础设施**：Linux、Nginx、操作系统、网络协议（TCP/UDP、HTTP/HTTPS、OSI 七层模型）、RabbitMQ
- **前端与客户端**：JavaScript、CSS、Vue.js、HTML、Android、微信小程序
- **AI 与智能化**：机器学习、NLP、图像处理、数据分析、AIGC
- **AI 工程化（近期主线）**：AI Agent 架构与多智能体协同、Ollama / ComfyUI 私有大模型部署、MCP 协议、Skill 资产化、大模型评测与上下文召回

## 写作风格

不同于「Hello World 式」的速食教程，作者的文章有三个鲜明特点：

1. **讲透原理** —— 不满足于告诉你「怎么做」，更在意解释「为什么这么做」；
2. **给出可落地的工程** —— 完整目录结构、核心代码、硬件选型、避坑清单，拿来就能改；
3. **有数据、有出处** —— 明确区分哪些是实测、哪些是预测、哪些不可横向比较，拒绝拍脑袋结论。

近期在腾讯云开发者社区连续产出《用 CodeArts 把一个自托管云相册真正做完》《Ollama 私有大模型部署与生态配置完全指南》《从零构建 AI Agent：一份写给工程师的深度开发指南》《一次讲透 HTTP 与 HTTPS》等长文，几乎保持日更节奏。

## 联系方式

- CSDN：[https://master336.blog.csdn.net](https://master336.blog.csdn.net)
- 腾讯云开发者社区：[https://cloud.tencent.com/developer/user/1558800](https://cloud.tencent.com/developer/user/1558800)

---

## ☕ 支持作者

看到这里，说明你已经陪我读到了文章的最后。

如果这些文字曾经帮你**少踩一个坑、少熬一个夜、少走一次弯路**，那它就是有价值的。写作这件事，靠的不只是兴趣，还有一台够用的机器、几个付费的实验环境、以及愿意花在查证与实测上的时间。

**你的每一份支持，都会变成下一篇文章里的一个真实实验、一次更深入的拆解。**

> 不用有压力 —— 一杯咖啡的钱，就足够让我开心很久。
> 当然，一个点赞、一条评论、一次转发，同样是最好的鼓励。

### 打赏渠道

<div align="center">

| 微信支付 | 支付宝 |
| :---: | :---: |
| ![微信支付二维码](images/wx.png) | ![支付宝二维码](images/zfb.jpg) |
| *推荐使用微信支付* | *支持信用卡 / 花呗付款* |

</div>

### 不打烊的支持方式

如果不方便打赏，下面这些同样珍贵：

- 👍 **点赞** —— 让更多人看到这篇内容
- ⭐ **收藏** —— 下次要用时能第一时间找到
- 💬 **评论** —— 你的问题常常是下一篇选题的起点
- 🔗 **转发** —— 把有用的东西分享给需要的朋友

感谢每一位读到这里的人。我们下篇文章见。

---

*Made with ❤️ by 源码猿（master336）*
