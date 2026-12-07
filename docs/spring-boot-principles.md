# Spring Boot 启动原理深度剖析：从 run() 到 Bean 就绪的完整链路

> 本文所有结论均来自 **麒麟 V10 (Kylin Linux Advanced Server V10) + JDK 21.0.2 + Maven 3.9.9** 上的真实运行。
> 验证版本：**Spring Boot 3.2.12 + Spring Framework 6.1.15**。
> 完整可运行工程：<https://pa.master336.cn:3080/share/java-demo-spring-boot.git>
>
> 文中每一段带"实测"的输出都是服务器真实日志，**每一个踩坑结论都来自真实的编译失败或运行异常**，
> 而不是文档摘抄。完整的 14 项实测输出见 `docs/evidence.txt`，原始日志见 `docs/startup.log`。

---

## 目录

1. [一个反直觉的开场](#一一个反直觉的开场)
2. [run() 的九步骨架](#二run-的九步骨架)
3. [启动事件时序：8 个节点](#三启动事件时序8-个节点)
4. [容器 refresh()：真正的启动主体](#四容器-refresh真正的启动主体)
5. [Bean 的完整生命周期](#五bean-的完整生命周期)
6. [自动装配机制全链路](#六自动装配机制全链路)
7. [配置加载与优先级](#七配置加载与优先级)
8. [自定义 Starter 的正确写法](#八自定义-starter-的正确写法)
9. [启动性能：定位慢启动](#九启动性能定位慢启动)
10. [扩展点全景与选型](#十扩展点全景与选型)
11. [踩坑实录](#十一踩坑实录)
12. [总结](#十二总结)

---

## 一、一个反直觉的开场

先看一段实测日志。这是本工程启动时的**真实输出**：

```
[启动事件] ApplicationEnvironmentPreparedEvent  cost=447ms  Environment 就绪，activeProfiles=[dev], propertySources=11
[ApplicationContextInitializer] 容器初始化：class=AnnotationConfigServletWebServerApplicationContext, id=java-demo-spring-boot, activeProfiles=[dev], 此时 Bean 定义数=5
[启动事件] ApplicationContextInitializedEvent  cost=518ms  容器已创建: AnnotationConfigServletWebServerApplicationContext, Bean 定义数=5
[启动事件] ApplicationPreparedEvent  cost=572ms  上下文已 refresh，Bean 定义数=6，但单例尚未全部实例化
[BeanDefinitionRegistryPostProcessor] 阶段1 注册前，已有 Bean 定义数=286，activeProfiles=[dev]
[BeanDefinitionRegistryPostProcessor] 阶段1 注册后，Bean 定义数=287
[BeanFactoryPostProcessor] 开始处理，此时 Bean 定义总数=287
[生命周期] 1. 实例化：构造器执行（依赖尚未注入）
[生命周期] 2. 属性填充：setter 注入完成，injectedValue=value-from-application-yml
[生命周期] 3. Aware 回调：ApplicationContextAware，此时 Bean 定义数=288
[生命周期] 5. 初始化：@PostConstruct 执行，可访问 Environment: server.port=18081
[自动装配] 创建 GreetingService，prefix=Hello, suffix=!, names=[dev-world, dev-spring]
[启动事件] ServletWebServerInitializedEvent  cost=3530ms  Web 服务器已初始化（Tomcat 已就绪，开始接受请求）
[启动事件] ContextRefreshedEvent  cost=3531ms  上下文 refresh 完成
[启动事件] ApplicationStartedEvent  cost=3546ms  单例已实例化完毕，Runner 即将执行
[CommandLineRunner] 原始命令行参数: [--server.port=18081, --debug]
[启动事件] ApplicationReadyEvent  cost=3652ms  应用就绪，Runner 已执行完毕，可以接受外部流量
```

**三个值得注意的事实**：

1. `ApplicationPreparedEvent` 时"Bean 定义数=6"，而 `ContextRefreshedEvent` 前变成 288 —— 中间那 282 个是**自动装配**加进来的。
2. `ApplicationPreparedEvent` 的名字里有 "Prepared"，日志也说"上下文已 refresh"，但此时**单例一个都还没实例化**。这是最容易误解的地方。
3. `ApplicationReadyEvent` 出现在最后，比 `ContextRefreshedEvent` 晚了一百多毫秒 —— 这段时间是 **Runner 执行**。

理解 Spring Boot 启动，本质上就是理解**这 8 个事件点之间发生了什么**。

---

## 二、run() 的九步骨架

![SpringApplication.run() 启动全流程](images/01-run-flow.png)

### 2.1 源码骨架

`SpringApplication.run()` 的真实结构（3.2.12 字节码实测）：

```java
public ConfigurableApplicationContext run(String... args) {
    // ① 启动计时器
    StopWatch stopWatch = new StopWatch();
    stopWatch.start();

    // ② 创建 SpringApplication 实例
    SpringApplication application = new SpringApplication(...);
    ...
    // ③ 准备 Environment
    ConfigurableEnvironment environment = prepareEnvironment(listeners, bootstrapContext, applicationArgs);
    // ④ 创建 ApplicationContext
    ConfigurableApplicationContext context = createApplicationContext();
    // ⑤ 准备上下文
    prepareContext(bootstrapContext, context, environment, listeners, applicationArgs, printedBanner);
    // ⑥ 刷新容器 —— 真正的启动主体
    refreshContext(context);
    // ⑦ afterRefresh
    afterRefresh(context, applicationArgs);
    // ⑧ 执行 Runner
    callRunners(context, applicationArgs);
    // ⑨ 发布就绪事件
    listeners.ready(context, timeTakenToStartup);
    return context;
}
```

### 2.2 关键私有方法签名（字节码实测）

```java
private Class<?> deduceMainApplicationClass();
private ConfigurableEnvironment prepareEnvironment(SpringApplicationRunListeners, DefaultBootstrapContext, ApplicationArguments);
private void prepareContext(DefaultBootstrapContext, ConfigurableApplicationContext, ConfigurableEnvironment, SpringApplicationRunListeners, ApplicationArguments, Banner);
private void callRunners(ConfigurableApplicationContext, ApplicationArguments);
private RuntimeException handleRunFailure(ConfigurableApplicationContext, Throwable, SpringApplicationRunListeners);
```

### 2.3 第一步：应用类型推断

`createApplicationContext()` 之前，Boot 要决定用哪种容器。它检查 classpath：

| classpath 特征 | `WebApplicationType` | 容器实现 |
|---|---|---|
| 有 `spring-web` + `spring-webmvc` | `SERVLET` | `AnnotationConfigServletWebServerApplicationContext` |
| 有 `spring-webflux` | `REACTIVE` | `AnnotationConfigReactiveWebServerApplicationContext` |
| 都没有 | `NONE` | `AnnotationConfigApplicationContext` |

**实测**（本工程引入 `spring-boot-starter-web`）：

```
容器已创建: AnnotationConfigServletWebServerApplicationContext, Bean 定义数=5
```

对应接口返回：

```json
{"contextClass":"org.springframework.boot.web.servlet.context.AnnotationConfigServletWebServerApplicationContext",
 "isWebServerContext":true,
 "webServerClass":"org.springframework.boot.web.embedded.tomcat.TomcatWebServer",
 "webServerPort":18081}
```

> 💡 **推断失败的后果**：如果你的应用同时引入了 web 和 webflux，Boot 会**报错并提示你设置
> `spring.main.web-application-type`**，而不是随便挑一个。

---

## 三、启动事件时序：8 个节点

![Spring Boot 启动事件时序](images/02-event-sequence.png)

### 3.1 完整时序（实测）

```
[启动事件] ApplicationEnvironmentPreparedEvent  cost=447ms  Environment 就绪，activeProfiles=[dev], propertySources=11
[启动事件] ApplicationContextInitializedEvent  cost=518ms  容器已创建，Bean 定义数=5
[启动事件] ApplicationPreparedEvent  cost=572ms  上下文已 refresh，Bean 定义数=6，但单例尚未全部实例化
[启动事件] ServletWebServerInitializedEvent  cost=3530ms  Web 服务器已初始化（Tomcat 已就绪，开始接受请求）
[启动事件] ContextRefreshedEvent  cost=3531ms  上下文 refresh 完成
[启动事件] ApplicationStartedEvent  cost=3546ms  单例已实例化完毕，Runner 即将执行
[启动事件] AvailabilityChangeEvent  cost=3646ms
[启动事件] ApplicationReadyEvent  cost=3652ms  应用就绪，Runner 已执行完毕，可以接受外部流量
[启动事件] AvailabilityChangeEvent  cost=3653ms
```

### 3.2 每个事件的语义

| 事件 | 时机 | 关键状态 |
|---|---|---|
| `ApplicationStartingEvent` | `run()` 入口 | Environment 未就绪 |
| `ApplicationEnvironmentPreparedEvent` | Environment 装配完 | PropertySource 已就位，容器未创建 |
| `ApplicationContextInitializedEvent` | 容器已创建 | Bean 定义**尚未加载**（实测仅 5 个） |
| `ApplicationPreparedEvent` | 上下文已 refresh | Bean 定义加载完（实测 6 个），**单例未实例化** |
| `ServletWebServerInitializedEvent` | Tomcat 初始化完 | 容器开始接受请求 |
| `ContextRefreshedEvent` | refresh 完成 | 所有单例已实例化 |
| `ApplicationStartedEvent` | refresh 之后 | Runner 即将执行 |
| `AvailabilityChangeEvent` | Liveness/Readiness 变化 | `ACCEPTING_TRAFFIC` |
| `ApplicationReadyEvent` | Runner 执行完 | **应用完全就绪** |
| `ApplicationFailedEvent` | 异常路径 | 启动失败 |

### 3.3 业务代码该挂在哪个事件上

**结论：挂 `ApplicationReadyEvent`。**

理由是实测时序给出的硬约束：

- `ContextRefreshedEvent` 时，**Runner 还没跑**、Tomcat 刚就绪 —— 此时做"注册到注册中心""预热缓存"可能过早；
- `ApplicationReadyEvent` 时，Runner 已执行完毕，容器完全就绪。

### 3.4 监听器注册方式与"重复注册"陷阱

```java
public class StartupEventListener implements ApplicationListener<ApplicationEvent>, Ordered {
    @Override
    public void onApplicationEvent(ApplicationEvent event) { ... }
}
```

注册方式二选一：

```java
// 方式 A：代码注册（推荐用于启动流程监听器）
application.addListeners(new StartupEventListener());

// 方式 B：@Component 注解（会被组件扫描）
@Component
public class StartupEventListener implements ApplicationListener<ApplicationEvent> { ... }
```

> ⚠️ **实测踩坑**：我最初同时用了 `@Component` 和 `application.addListeners(...)`，
> 结果**每个事件都被打印了两遍**：
> ```
> [启动事件] ApplicationReadyEvent  cost=3012ms ...
> [启动事件] ApplicationReadyEvent  cost=3012ms ...
> ```
> 原因：组件扫描注册一次，`addListeners` 又注册一次。
> 生产中这类重复注册会导致**副作用被执行两次**（重复写库、重复注册服务）。
> **同一个监听器只能选一种注册方式。**

---

## 四、容器 refresh()：真正的启动主体

`SpringApplication.refreshContext()` 只是薄薄一层包装，真正的重活是
`AbstractApplicationContext.refresh()` —— Spring Framework 的经典 12 步。

![AbstractApplicationContext.refresh() 的 12 个步骤](images/03-refresh-steps.png)

### 4.1 十二步与 Spring Boot 的对应关系

| 步骤 | Spring Framework 原生 | Spring Boot 的扩展 |
|---|---|---|
| 1. `prepareRefresh()` | 初始化属性、校验必需属性 | — |
| 2. `obtainFreshBeanFactory()` | 获取 BeanFactory | — |
| 3. `prepareBeanFactory()` | 设置类加载器、SpEL 解析器 | 注册 `ApplicationContextAwareProcessor` |
| 4. `postProcessBeanFactory()` | 子类钩子 | **Servlet 版本在这里创建 `WebServer`** |
| 5. `invokeBeanFactoryPostProcessors()` | 执行 BFPP | **★ 自动装配在这里发生** |
| 6. `registerBeanPostProcessors()` | 注册所有 BPP | — |
| 7. `initMessageSource()` | 国际化 | — |
| 8. `initApplicationEventMulticaster()` | 事件广播器 | — |
| 9. `onRefresh()` | 子类钩子 | **创建内嵌 Servlet 容器** |
| 10. `registerListeners()` | 注册监听器 | 广播 `ContextRefreshedEvent` |
| 11. `finishBeanFactoryInitialization()` | **实例化所有非懒加载单例** | — |
| 12. `finishRefresh()` | 发布 `ContextRefreshedEvent` | **★ 启动 Tomcat** |

### 4.2 第 5 步是自动装配的战场

`invokeBeanFactoryPostProcessors()` 内部有严格的顺序：

```
① 所有 BeanDefinitionRegistryPostProcessor（BDRPP）
   └─ 其中 ConfigurationClassPostProcessor 负责：
      ├─ 解析 @Configuration 类
      ├─ 处理 @ComponentScan
      ├─ 处理 @Import → 触发 AutoConfigurationImportSelector
      └─ 评估 @Conditional* 条件
② 普通 BeanFactoryPostProcessor（BFPP）
```

**实测证据**：

```
[BeanDefinitionRegistryPostProcessor] 阶段1 注册前，已有 Bean 定义数=286
[BeanDefinitionRegistryPostProcessor] 阶段1 注册后，Bean 定义数=287
[BeanDefinitionRegistryPostProcessor] 阶段2，Bean 定义总数=287，自定义 Starter 自动配置是否已注册=true
[BeanFactoryPostProcessor] 开始处理，此时 Bean 定义总数=287
```

- **阶段 1**（`postProcessBeanDefinitionRegistry`）：`@Configuration` 还没解析，只有 286 个 Bean 定义（来自 Boot 自身的自动配置 + 组件扫描的基础部分）；
- **阶段 2**：配置类已解析，`GreetingAutoConfiguration` 已注册。

### 4.3 BDRPP 与 BFPP 的本质区别

| | BeanDefinitionRegistryPostProcessor | BeanFactoryPostProcessor |
|---|---|---|
| 作用对象 | **注册** Bean 定义 | **修改** Bean 定义 |
| 执行时机 | 更早（配置类解析前后） | 稍后 |
| 典型实现 | `ConfigurationClassPostProcessor` | `PropertySourcesPlaceholderConfigurer` |

实测中 `DemoBeanFactoryPostProcessor` 把懒加载的 Bean 改成立即初始化：

```
[BeanFactoryPostProcessor] Bean 'applicationTaskExecutor' 原本是懒加载，改为立即初始化
[BeanFactoryPostProcessor] Bean 'mvcHandlerMappingIntrospector' 原本是懒加载，改为立即初始化
```

### 4.4 一个真实踩坑：getBeanNamesForType 的陷阱

我最初用这个 API 找出所有懒加载 Bean：

```java
// ❌ 错误写法
String[] lazyNames = beanFactory.getBeanNamesForType(Object.class, true, false);
```

启动直接失败：

```
org.springframework.beans.factory.NoSuchBeanDefinitionException:
  No bean named 'org.springframework.boot.context.ContextIdApplicationContextInitializer$ContextId' available
	at com.example.boot.extension.DemoBeanFactoryPostProcessor.postProcessBeanFactory(DemoBeanFactoryPostProcessor.java:49)
```

**原因**：`getBeanNamesForType(Type, boolean includeNonSingletons, boolean allowEagerInit)` 的
第三个参数 `allowEagerInit=false` 表示"不要为了类型匹配而提前初始化 FactoryBean"。
但 Boot 注册的某些特殊 Bean（如 `ContextId`）的 `FactoryBean#getObjectType()`
在解析阶段就会访问 BeanFactory，导致 `getBeanDefinition()` 找不到而抛异常。

**正确写法**：

```java
// ✅ 遍历 Bean 名字，不触发类型解析
for (String name : beanFactory.getBeanDefinitionNames()) {
    BeanDefinition definition = beanFactory.getBeanDefinition(name);
    if (definition.isLazyInit()) {
        definition.setLazyInit(false);
    }
}
```

---

## 五、Bean 的完整生命周期

![Bean 的完整生命周期与介入点](images/05-bean-lifecycle.png)

### 5.1 八步生命周期（实测）

```java
@Component
public class LifecycleBean implements ApplicationContextAware {

    public LifecycleBean() {
        log.info("[生命周期] 1. 实例化：构造器执行（依赖尚未注入）");
    }

    @Autowired
    public void setInjectedValue(AppLifecycleProperties properties) {
        log.info("[生命周期] 2. 属性填充：setter 注入完成");
    }

    @Override
    public void setApplicationContext(ApplicationContext ctx) {
        log.info("[生命周期] 3. Aware 回调：ApplicationContextAware");
    }

    @PostConstruct
    public void init() {
        log.info("[生命周期] 5. 初始化：@PostConstruct 执行");
    }

    @PreDestroy
    public void destroy() {
        log.info("[生命周期] 8. 销毁：@PreDestroy 执行");
    }
}
```

**实测输出**：

```
[生命周期] 1. 实例化：构造器执行（依赖尚未注入）
[生命周期] 2. 属性填充：setter 注入完成，injectedValue=value-from-application-yml
[生命周期] 3. Aware 回调：ApplicationContextAware，此时 Bean 定义数=288，容器类型=AnnotationConfigServletWebServerApplicationContext
[生命周期] 5. 初始化：@PostConstruct 执行，可访问 Environment: server.port=18081
```

### 5.2 关键结论

**结论 1：构造器里拿不到注入的依赖。**

第 1 步先于第 2 步，构造器执行时字段还是 `null`。这是构造器注入优于 setter 注入的根本原因：
构造器注入能保证对象创建后立即处于完整状态。

**结论 2：`@PostConstruct` 里可以访问 Environment。**

实测 `server.port=18081` 正确读出。因为 Aware 回调（第 3 步）在 `@PostConstruct`（第 5 步）之前。

**结论 3：Aware 回调有固定顺序。**

```
BeanNameAware → BeanClassLoaderAware → BeanFactoryAware → EnvironmentAware
→ EmbeddedValueResolverAware → ResourceLoaderAware → ApplicationEventPublisherAware
→ MessageSourceAware → ApplicationContextAware
```

### 5.3 AOP 代理在第 6 步创建

`postProcessAfterInitialization` 返回**非 null 对象**就会替换掉原 Bean —— 这正是
`AbstractAutoProxyCreator`（Spring AOP 的核心）创建代理的地方。

**这带来一个重要推论**：一个 Bean 的**实际类型**（可能是代理）与**声明类型**可能不同。
所以：

```java
// ⚠️ 注入时按接口注入更安全
@Autowired private GreetingService service;      // 推荐
@Autowired private GreetingServiceImpl service;  // 可能拿不到
```

---

## 六、自动装配机制全链路

![Spring Boot 3.x 自动装配机制全链路](images/04-auto-configuration.png)

### 6.1 触发链条

```
@SpringBootApplication
    ├─ @SpringBootConfiguration  → @Configuration
    ├─ @ComponentScan            → 扫描用户组件
    └─ @EnableAutoConfiguration → @Import(AutoConfigurationImportSelector.class)
                                        ↓
              读取 META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
                                        ↓
                          得到 152 个候选自动配置类（Boot 3.2.12 实测）
                                        ↓
                          ConfigurationClassParser 评估 @Conditional* 条件
                                        ↓
                    匹配 → 注册 Bean 定义 ；不匹配 → 完全跳过
```

### 6.2 Spring Boot 3.x 的注册方式变化

这是 Boot 2.7 → 3.0 最容易被忽略的破坏性变更：

| | Boot 2.x | Boot 3.x |
|---|---|---|
| 自动配置注册位置 | `META-INF/spring.factories` | `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` |
| 键名 | `EnableAutoConfiguration` | 无（文件即列表，一行一个类） |
| 其他扩展点 | `spring.factories` | **仍然用 `spring.factories`** |

本工程的 Starter 用的就是新格式：

```properties
# custom-starter/src/main/resources/META-INF/spring/
#   org.springframework.boot.autoconfigure.AutoConfiguration.imports
com.example.starter.autoconfigure.GreetingAutoConfiguration
```

### 6.3 条件注解速查

| 注解 | 生效条件 |
|---|---|
| `@ConditionalOnClass` | classpath 存在某个类 |
| `@ConditionalOnMissingClass` | classpath 不存在某个类 |
| `@ConditionalOnMissingBean` | 容器中没有同类型 Bean |
| `@ConditionalOnBean` | 容器中已存在某个 Bean |
| `@ConditionalOnProperty` | 配置项匹配 |
| `@ConditionalOnWebApplication` | 是 Web 应用（可区分 Servlet/ Reactive） |

### 6.4 实测：条件评估报告

开启 `debug: true`（或 `--debug`）后，Boot 会打印所有自动配置的匹配情况：

```
GreetingAutoConfiguration matched:
GreetingAutoConfiguration#greetingService matched:
```

**这是排查"为什么我的自动配置没生效"的第一利器。**

实测统计（来自 `/actuator/beans`）：

```
上下文: java-demo-spring-boot
Bean 总数: 276
AutoConfiguration 相关 Bean 数: 75
含 GreetingService: True
```

> 📌 **注意**：`Bean 总数 276` ≠ `AutoConfiguration 相关 75`。
> 前者包含 Tomcat、MVC、Jackson 等一切，后者只是标记为 `@AutoConfiguration` 的那些。
> 一个 Web 应用自动引入 276 个 Bean 是正常量级，不必惊讶。

### 6.5 用户覆盖：@ConditionalOnMissingBean 的意义

```java
@Bean
@ConditionalOnMissingBean
public GreetingService greetingService(GreetingProperties properties) {
    return new GreetingService(properties);
}
```

**语义**："如果用户没自己定义 `GreetingService`，才用我的。"

实测验证（`GreetingAutoConfigurationTests#用户自定义Bean时应该退让`）：

```java
@Configuration(proxyBeanMethods = false)
static class UserProvidedGreetingConfiguration {
    @Bean
    GreetingService greetingService(GreetingProperties properties) {
        return new GreetingService(properties) {
            @Override public String greet(String name) { return "user-provided"; }
        };
    }
}
```

**这是 Starter 最重要的约定**：永远给用户留覆盖机会。

---

## 七、配置加载与优先级

### 7.1 完整的优先级链（从高到低）

```
1. 命令行参数              --server.port=8080
2. SPRING_APPLICATION_JSON
3. ServletConfig / ServletContext 参数
4. JNDI (java:comp/env)
5. Java System Properties   -Dserver.port=8080
6. OS 环境变量              SERVER_PORT=8080
7. 随机值                   ${random.uuid}
8. profile 专属配置          application-{profile}.yml
9. 通用配置                  application.yml
10. @PropertySource
11. SpringApplication.setDefaultProperties()
12. 框架自带默认值
```

### 7.2 实测 PropertySource 顺序

`/actuator/env` 返回的真实顺序（**高 → 低**）：

```
 - server.ports
 - demoEnvironmentPostProcessor        ← 我通过 EnvironmentPostProcessor 注入的
 - commandLineArgs
 - servletContextInitParams
 - systemProperties
 - systemEnvironment
 - Config resource 'class path resource [application-dev.yml]' via location 'optional:classpath:/'
 - Config resource 'class path resource [application.yml]' via location 'optional:classpath:/'
 - defaultProperties
```

> 💡 **两个观察**：
> 1. `application-dev.yml` 排在 `application.yml` **之前** —— profile 专属配置优先级更高；
> 2. `demoEnvironmentPostProcessor` 排第 2 —— 我用 `addFirst()` 注入的 PropertySource
>    优先级**高于命令行参数**。这是"用代码强制覆盖配置"的手段，但生产中要慎用。

### 7.3 EnvironmentPostProcessor：配置加载阶段的介入点

```java
public class DemoEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Map<String, Object> props = new HashMap<>();
        props.put("demo.env.post-processed", "true");

        // addFirst → 优先级最高
        environment.getPropertySources()
                   .addFirst(new MapPropertySource("demoEnvironmentPostProcessor", props));
    }
}
```

**注册方式**（`META-INF/spring.factories`）：

```properties
org.springframework.boot.env.EnvironmentPostProcessor=\
com.example.boot.extension.DemoEnvironmentPostProcessor
```

**实测验证**（`/api/container` 与 actuator 都确认 `demoEnvironmentPostProcessor` 在 PropertySource 列表中）：

```java
assertThat(context.getEnvironment().getProperty("demo.env.post-processed")).isEqualTo("true");
```

**典型用途**：接入配置中心、注入启动期才知道的信息（如随机端口、机器 IP）。

---

## 八、自定义 Starter 的正确写法

### 8.1 完整结构

```
custom-starter/
├── pom.xml
└── src/main/
    ├── java/com/example/starter/
    │   ├── GreetingService.java                    ← 纯业务 POJO
    │   ├── properties/GreetingProperties.java      ← 配置属性
    │   └── autoconfigure/GreetingAutoConfiguration.java  ← 自动装配入口
    └── resources/META-INF/spring/
        └── org.springframework.boot.autoconfigure.AutoConfiguration.imports
```

### 8.2 自动装配类

```java
@AutoConfiguration
@EnableConfigurationProperties(GreetingProperties.class)
@ConditionalOnProperty(prefix = "demo.greeting", name = "enabled",
                         havingValue = "true", matchIfMissing = true)
public class GreetingAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public GreetingService greetingService(GreetingProperties properties) {
        log.info("[自动装配] 创建 GreetingService，prefix={}, suffix={}, names={}",
                properties.getPrefix(), properties.getSuffix(), properties.getNames());
        return new GreetingService(properties);
    }
}
```

**实测输出**：

```
[自动装配] 创建 GreetingService，prefix=Hello, suffix=!, names=[dev-world, dev-spring]
```

注意 `prefix=Hello` 而不是 `application.yml` 里写的 `您好` —— 因为
`application-dev.yml` 覆盖了它。**这同时验证了 profile 专属配置的优先级。**

### 8.3 `@AutoConfiguration` 与 `@Configuration` 的区别

`@AutoConfiguration` 是 `@Configuration(proxyBeanMethods = false)` 的元注解。

`proxyBeanMethods = false` 意味着：这个配置类内部的方法调用**不会被 CGLIB 代理拦截**。

```java
@Configuration(proxyBeanMethods = true)   // 默认：内部调用走代理，每次都查容器
public class Foo {
    @Bean public A a() { return new A(); }
    @Bean public B b() { return new B(a()); }  // 这里的 a() 会走代理
}

@Configuration(proxyBeanMethods = false)   // 自动配置用这个：直接调用，Bean 不重复创建
public class Foo { ... }
```

对自动配置类而言，关闭代理能**减少启动开销**（不用为每个配置类生成 CGLIB 代理）。

### 8.4 Starter 编写要点

| 要点 | 说明 |
|---|---|
| **必须显式声明日志依赖** | `spring-boot-autoconfigure` **不传递** `slf4j-api` |
| **可选依赖标 `optional`** | 配合 `@ConditionalOnClass` 使用 |
| **属性类不加 `@Component`** | 由 `@EnableConfigurationProperties` 触发注册 |
| **业务类保持纯净** | 不依赖 Spring API，便于单元测试 |

**实测踩坑**（日志依赖缺失）：

```
[ERROR] .../GreetingAutoConfiguration.java:[5,17] package org.slf4j does not exist
[ERROR] .../GreetingAutoConfiguration.java:[6,17] package org.slf4j does not exist
```

修复：

```xml
<dependency>
    <groupId>org.slf4j</groupId>
    <artifactId>slf4j-api</artifactId>
</dependency>
```

### 8.5 用 ApplicationContextRunner 测试自动装配

```java
class GreetingAutoConfigurationTests {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(GreetingAutoConfiguration.class));

    @Test
    void 应该创建默认的GreetingService() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(GreetingService.class);
            assertThat(context.getBean(GreetingService.class).greet("Spring"))
                    .isEqualTo("Hello, Spring!");
        });
    }

    @Test
    void enabled为false时不应该装配() {
        contextRunner.withPropertyValues("demo.greeting.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(GreetingService.class));
    }
}
```

`ApplicationContextRunner` 相比 `@SpringBootTest` 的优势：**不启动 Web 容器**、速度快、
能精确控制自动配置类与属性，从而验证条件装配的**每一个分支**。

---

## 九、启动性能：定位慢启动

### 9.1 用 ApplicationStartup 采集启动耗时

Spring Framework 6 / Boot 3.x 提供了官方的启动耗时采集能力。

```java
BufferingApplicationStartup applicationStartup = new BufferingApplicationStartup(4096);
application.setApplicationStartup(applicationStartup);

ConfigurableApplicationContext context = application.run(args);

// 启动后 dump
StartupTimeline timeline = applicationStartup.getBufferedTimeline();
```

**实测输出**（本工程真实数据）：

```
========== 启动阶段耗时明细（Boot 内置 BufferingApplicationStartup 采集）==========
   2566 ms  |  spring.context.refresh
   1120 ms  |  spring.context.beans.post-process
    939 ms  |  spring.context.beandef-registry.post-process
    926 ms  |  spring.context.config-classes.parse
    583 ms  |  spring.boot.webserver.create
    328 ms  |  spring.boot.application.environment-prepared
    265 ms  |  spring.beans.instantiate
    231 ms  |  spring.beans.instantiate
    168 ms  |  spring.beans.instantiate
     97 ms  |  spring.boot.application.started
     86 ms  |  spring.beans.instantiate
     79 ms  |  spring.beans.instantiate
     75 ms  |  spring.beans.instantiate
     67 ms  |  spring.beans.instantiate
     63 ms  |  spring.context.bean-factory.post-process
总计 316 个启动阶段，采集时间点 2026-12-07T14:07:56.337286634Z
```

**怎么读这张表**：

- `spring.context.refresh`（2566ms）是总耗时，它包含下面所有子步骤；
- `spring.context.config-classes.parse`（926ms）= **解析 @Configuration 类 + 评估自动配置条件**，
  这就是自动装配的开销；
- `spring.boot.webserver.create`（583ms）= 创建 Tomcat；
- 多个 `spring.beans.instantiate` = 各个单例 Bean 的实例化耗时。

> ⚠️ **一个必须注意的时机问题**：把 `ApplicationStartup` 做成 `@Component` 是**无效的**。
> 因为启动步骤的采集发生在容器 refresh 阶段，那时组件扫描还没发生，
> 你的 Bean 根本不会被 Boot 调用。**必须在 `run()` 之前通过
> `application.setApplicationStartup(...)` 设置。**

### 9.2 生产环境的启动优化

| 手段 | 配置 | 效果 |
|---|---|---|
| 排除不需要的自动配置 | `spring.autoconfigure.exclude` | 直接减少 Bean 数量 |
| 懒加载 | `spring.main.lazy-initialization=true` | 非懒 Bean 延后到首次使用 |
| 关闭 JMX | `spring.autoconfigure.exclude=...JmxAutoConfiguration` | 省去 JMX 注册 |
| AOT 编译 | `spring-boot:aot`（GraalVM） | 跳过反射，减少启动时间 |

> 💡 本工程已排除 JMX 自动配置：
> ```yaml
> spring:
>   autoconfigure:
>     exclude:
>       - org.springframework.boot.autoconfigure.admin.SpringApplicationAdminJmxAutoConfiguration
> ```

---

## 十、扩展点全景与选型

![Spring Boot 启动扩展点全景](images/06-extension-points.png)

### 10.1 按执行时机排列

| 扩展点 | 时机 | 注册方式 | 典型用途 |
|---|---|---|---|
| `EnvironmentPostProcessor` | Environment 准备后 | `spring.factories` | 改配置值、加 Profile |
| `ApplicationContextInitializer` | 容器创建后、refresh 前 | `spring.factories` | 改容器结构 |
| `BeanDefinitionRegistryPostProcessor` | 配置类解析前后 | `@Component` | **注册** Bean 定义 |
| `ConfigurationClassPostProcessor` | 配置类解析 | Boot 内置 | 解析 `@Configuration` + 自动装配 |
| `BeanFactoryPostProcessor` | BFPP 阶段 | `@Component` | **修改** Bean 定义 |
| `BeanPostProcessor` | Bean 实例化中 | `@Component` | 改 Bean 实例、AOP 代理 |
| `ApplicationListener` | 各阶段 | `@Component` 或 `addListeners` | 监听启动事件 |
| `CommandLineRunner` / `ApplicationRunner` | refresh 之后 | `@Component` | 启动后置任务 |

### 10.2 选型原则

> **能用更晚的扩展点解决，就不要用更早的。**

越早的扩展点越难调试，而且可能破坏其他组件的预期：

- 需要改**配置值** → `EnvironmentPostProcessor`
- 需要改**Bean 定义** → `BeanFactoryPostProcessor`
- 需要改**Bean 实例** → `BeanPostProcessor`
- 需要在**启动后**做事 → `ApplicationRunner`

### 10.3 Runner 的两种形态

```java
@Component
@Order(1)
public class DemoApplicationRunner implements ApplicationRunner, CommandLineRunner {

    @Override
    public void run(ApplicationArguments args) {
        // 已解析为"选项名 → 值"
        args.getOptionNames();      // [debug, server.port]
        args.getOptionValues("server.port");  // [18081]
    }

    @Override
    public void run(String... args) {
        // 原始命令行
        // [--server.port=18081, --debug]
    }
}
```

**实测输出**：

```
[ApplicationRunner] 启动参数: [debug, server.port]
[ApplicationRunner] 非选项参数: []
[ApplicationRunner] 端口参数值: [18081]
[CommandLineRunner] 原始命令行参数: [--server.port=18081, --debug]
```

**顺序规则**：两者都按 `@Order`/`Ordered` 排序，数值小的先执行；
同时实现两个接口时，**先执行 `CommandLineRunner`**。

---

## 十一、踩坑实录

以下每一条都是我在写这个工程时**真实踩到**的，全部有服务器上的报错为证。

### 坑 1：漏掉 `@EnableAutoConfiguration` → Tomcat 起不来

**报错**：

```
org.springframework.boot.web.context.MissingWebServerFactoryBeanException:
  No qualifying bean of type 'ServletWebServerFactory' available
```

```
Description:
Web application could not be started as there was no
org.springframework.boot.web.servlet.server.ServletWebServerFactory bean defined in the context.

Action:
Check your application's dependencies for a supported servlet web server.
Check the configured web application type.
```

**原因**：主类没加 `@SpringBootApplication`（或只加了 `@ComponentScan`），
`@EnableAutoConfiguration` 缺失 → 自动装配没开启 → `TomcatServletWebServerFactory` 没注册。

**这恰恰证明了自动装配不是魔法** —— 它由 `@EnableAutoConfiguration` 这个注解显式触发。

### 坑 2：`SpringApplication` 没有 `setDebug(boolean)`

我曾想用代码开启条件评估报告：

```java
// ❌ 编译报错：cannot find symbol: method setDebug(boolean)
application.setDebug(true);
```

**正确做法**：设置 `debug=true` 属性（配置文件或 `System.setProperty("debug", "true")`），
等价于命令行 `--debug`。

### 坑 3：`getBeanNamesForType(Object.class, true, false)` 导致启动失败

**报错**：

```
org.springframework.beans.factory.NoSuchBeanDefinitionException:
  No bean named 'org.springframework.boot.context.ContextIdApplicationContextInitializer$ContextId' available
	at com.example.boot.extension.DemoBeanFactoryPostProcessor.postProcessBeanFactory(...)
```

**原因**：`allowEagerInit=false` 仍会触发对特殊 `FactoryBean` 的类型解析。

**修复**：改用 `getBeanDefinitionNames()` 遍历。

### 坑 4：Starter 缺 slf4j 依赖

**报错**：

```
[ERROR] GreetingAutoConfiguration.java:[5,17] package org.slf4j does not exist
```

**原因**：`spring-boot-autoconfigure` **不传递** `slf4j-api`。

**修复**：显式声明 `slf4j-api` 依赖。

### 坑 5：监听器重复注册导致事件打印两遍

**现象**：

```
[启动事件] ApplicationReadyEvent  cost=3012ms ...
[启动事件] ApplicationReadyEvent  cost=3012ms ...   ← 同样的事件出现两次
```

**原因**：同时用了 `@Component`（被扫描）和 `application.addListeners(...)`。

**修复**：二选一。

### 坑 6：`ApplicationContextAware` 的参数类型不能收窄

我曾这样写：

```java
// ❌ 编译报错：method does not override or implement a method from a supertype
@Override
public void setApplicationContext(ConfigurableApplicationContext ctx) { ... }
```

**原因**：接口签名固定为 `setApplicationContext(ApplicationContext)`，
收窄参数类型会破坏 `@Override`。

**修复**：保持接口签名，在方法体内转型。

### 坑 7：`StartupTimeline.getEvents()` 而不是 `getTimelineEvents()`

**报错**：`cannot find symbol: method getTimelineEvents()`。

**修复**：用 `getEvents()`。写这类代码时，**先反编译看一眼真实签名**，
比凭记忆猜要快得多。

### 坑 8：`ApplicationStartup` 做成 `@Component` 是无效的

**现象**：`StartupStepAnalyzer` 被扫描成 Bean 了，但 `start()` 从未被调用，
启动耗时一条也采集不到。

**原因**：启动步骤采集发生在容器 refresh 阶段，那时组件扫描还没发生。

**修复**：在 `main()` 里 `new BufferingApplicationStartup(...)` 并
`application.setApplicationStartup(...)`。

### 坑 9：SLF4J 用不了 `String.format` 的占位符

```java
// ❌ 输出：{:<52} ms（占位符原样打印）
log.info("  {:<52} {} ms", name, duration);

// ✅ 正确
log.info("  {} ms  |  {}", duration, name);
```

**原因**：SLF4J 用 `{}` 占位符（数量必须与参数个数一致），
不支持 `{:<52}` 这种宽度格式。

### 坑 10：构建残留导致 `spring.factories` 丢失（最隐蔽的一个）

**现象**：`EnvironmentPostProcessor` 注册在 `spring.factories` 里，
但启动时**静默不执行** —— 没有报错，没有日志，就是不生效。

**排查过程**（这才是真正耗时的地方）：

1. 确认 `spring.factories` 文件内容正确 → ✅ `Properties.load()` 解析正常
2. 确认 jar 内有该文件 → ✅ 981 字节，内容完整
3. 确认类在 classpath 上 → ✅
4. 本地用同样代码构建运行 → ✅ **完全正常**！
5. 服务器上 `mvn clean package` 后重新运行 → ✅ **恢复正常**

**根因**：我的同步脚本用 `tar` 打包上传，但服务器上残留了旧的 `target/` 目录。
`mvn clean` 之前的增量构建没有把 `spring.factories` 正确复制到 `target/classes`，
导致打包出的 jar 里内容不全。

**修复**：同步脚本先删除服务器上的旧目录再解压，并在构建脚本里加校验：

```bash
echo "=== 校验 spring.factories 已进入产物 ==="
unzip -p boot-app/target/boot-app.jar META-INF/spring.factories | grep -E "EnvironmentPostProcessor"
```

> 💡 **教训**：**扩展点"静默失效"是最难排查的一类问题**。
> 当某个扩展点不生效时，除了检查代码，还要检查**构建产物里资源文件是否真的存在**。
> 本工程后来把"校验 spring.factories 已进入产物"固化进了构建脚本。

### 坑 11：早期阶段用 SLF4J 打日志会丢失

**现象**：`EnvironmentPostProcessor` 明明执行了（`/actuator/env` 里能看到它注入的
`demoEnvironmentPostProcessor` PropertySource），但**日志里一行都没有**。

**原因**：`EnvironmentPostProcessor` 在 Environment 准备阶段执行，
此时 **Logback 的配置还没生效** —— `logging.level.*` 是通过 `application.yml` 生效的，
而该文件本身也要经过配置加载流程。通过 SLF4J 打出的日志因此被丢弃。

**修复**：早期阶段直接用 `System.out`：

```java
// ★ 早期阶段必须用 System.out，不能用 log.info
System.out.println("[EnvironmentPostProcessor] 已注入 PropertySource ...");
```

Boot 自己解决这个问题的方案是 `DeferredLogFactory`（延迟日志工厂）——
先缓存日志，等日志系统就绪后再回放。简单场景用 `System.out` 即可。

### 坑 12：调试时 plink 会杀掉后台进程

用 `plink "cmd &"` 启动后台进程，命令返回后**子进程会被一起杀掉**，
日志文件根本没生成。**必须把启动逻辑写进脚本文件**，用 `nohup ... &` 在脚本内部启动。

---

## 十二、总结

Spring Boot 的启动原理，可以浓缩成三句话：

### 1. 启动 = 事件驱动的状态机

8 个关键事件（`ApplicationStartingEvent` → `ApplicationReadyEvent`）
标记了容器从"空壳"到"就绪"的每个阶段。理解事件语义，
比记住 `run()` 的代码行数有用得多。

### 2. 启动 = 条件装配 + 实例化

`ConfigurationClassPostProcessor` 在 refresh 第 5 步解析配置类、评估条件、注册 Bean 定义；
`finishBeanFactoryInitialization` 在第 11 步实例化所有非懒加载单例。
**Bean 定义的数量**（实测 6 → 287）直观反映了自动装配的规模。

### 3. 启动的可观测性是内置的

`ApplicationStartup`（Boot 3.x）、`/actuator/env`（配置来源）、
`/actuator/beans`（Bean 清单）、`debug: true`（条件评估报告）
构成了一套完整的启动诊断工具链。**排查启动问题，先看这四个。**

---

## 附录 A：工程结构

```
java-demo-spring-boot/
├── pom.xml                                  父 POM（Boot 3.2.12 / JDK 21）
├── custom-starter/                          自定义 Starter
│   └── src/main/
│       ├── java/com/example/starter/
│       │   ├── GreetingService.java
│       │   ├── properties/GreetingProperties.java
│       │   └── autoconfigure/GreetingAutoConfiguration.java
│       └── resources/META-INF/spring/
│           └── org.springframework.boot.autoconfigure.AutoConfiguration.imports
├── boot-app/                                演示应用
│   ├── src/main/java/com/example/boot/
│   │   ├── BootApplication.java             启动入口（显式装配启动过程）
│   │   ├── config/AppLifecycleProperties.java
│   │   ├── extension/
│   │   │   ├── StartupEventListener.java    启动事件监听
│   │   │   ├── DemoEnvironmentPostProcessor.java
│   │   │   ├── DemoContextInitializer.java
│   │   │   ├── DemoBeanDefinitionRegistryPostProcessor.java
│   │   │   ├── DemoBeanFactoryPostProcessor.java
│   │   │   ├── DemoBeanPostProcessor.java
│   │   │   ├── DemoApplicationRunner.java
│   │   │   ├── LifecycleBean.java           Bean 生命周期观察
│   │   │   └── StartupStepAnalyzer.java     启动耗时分析
│   │   └── web/DemoController.java
│   ├── src/main/resources/
│   │   ├── application.yml
│   │   ├── application-dev.yml
│   │   └── META-INF/spring.factories
│   └── src/test/java/com/example/boot/
│       ├── GreetingAutoConfigurationTests.java
│       └── StartupFlowTests.java
├── scripts/
│   ├── gen_images.py                        配图生成脚本
│   ├── start.sh                             启动脚本
│   └── verify.sh                            14 项能力验证
├── images/                                  博客配图（6 张 PNG）
└── docs/
    ├── spring-boot-principles.md            本博客
    ├── evidence.txt                         14 项实测输出
    └── startup.log                          完整启动日志
```

## 附录 B：构建与运行

```bash
# 构建
mvn clean package

# 运行（debug: true 已在 application.yml 中配置）
java -jar boot-app/target/boot-app.jar --server.port=18081

# 验证
curl "http://127.0.0.1:18081/api/greet?name=SpringBoot"
curl "http://127.0.0.1:18081/api/container"
curl "http://127.0.0.1:18081/actuator/env"
curl "http://127.0.0.1:18081/actuator/beans"
```

## 附录 C：验证环境

```
OS              : Kylin Linux Advanced Server V10 (Lance), x86_64, kernel 4.19.90
JDK             : OpenJDK 21.0.2 (Temurin)
Maven           : Apache Maven 3.9.9
Spring Boot     : 3.2.12
Spring Framework: 6.1.15
Tomcat          : 10.1.33 (内嵌)
```

---

> 完整源码与实测日志已推送至：
> **<https://pa.master336.cn:3080/share/java-demo-spring-boot.git>**
>
> `git clone https://pa.master336.cn:3080/share/java-demo-spring-boot.git`
