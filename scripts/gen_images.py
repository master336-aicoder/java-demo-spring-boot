"""生成 Spring Boot 启动原理博客的架构配图。

全部使用 matplotlib 绘制，输出 PNG 到 images/ 目录。
"""
import os
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.patches import FancyBboxPatch, FancyArrowPatch, Circle
import matplotlib.patches as mpatches

plt.rcParams["font.sans-serif"] = ["Microsoft YaHei", "SimHei"]
plt.rcParams["axes.unicode_minus"] = False
plt.rcParams["figure.dpi"] = 130
plt.rcParams["savefig.dpi"] = 130

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "images")
os.makedirs(OUT, exist_ok=True)

C_MAIN = "#1f4e79"
C_MAIN_L = "#dce9f7"
C_ACCENT = "#c55a11"
C_ACCENT_L = "#fbe5d6"
C_GREEN = "#2e7d32"
C_GREEN_L = "#e3f2e0"
C_PURPLE = "#6a1b9a"
C_PURPLE_L = "#f0e4f7"
C_RED = "#c0392b"
C_RED_L = "#fdecea"
C_GRAY = "#5a5a5a"
C_GRAY_L = "#f0f0f0"
C_BORDER = "#2c3e50"


def box(ax, x, y, w, h, text, fc, ec, fs=10, bold=False, tc="#1a1a1a", radius=0.012, lw=1.4):
    p = FancyBboxPatch((x, y), w, h,
                       boxstyle=f"round,pad=0,rounding_size={radius}",
                       linewidth=lw, edgecolor=ec, facecolor=fc, zorder=2)
    ax.add_patch(p)
    ax.text(x + w / 2, y + h / 2, text, ha="center", va="center",
            fontsize=fs, color=tc, zorder=3,
            fontweight="bold" if bold else "normal", linespacing=1.5)
    return x + w / 2, y + h / 2


def arrow(ax, p1, p2, label="", color=C_BORDER, style="-|>", lw=1.6, rad=0.0,
          fs=8.5, lcolor=None, ls="-", zorder=1):
    ax.add_patch(FancyArrowPatch(p1, p2, arrowstyle=style, mutation_scale=13,
                                 linewidth=lw, color=color, zorder=zorder,
                                 linestyle=ls, connectionstyle=f"arc3,rad={rad}"))
    if label:
        mx, my = (p1[0] + p2[0]) / 2, (p1[1] + p2[1]) / 2
        if abs(p2[0] - p1[0]) > abs(p2[1] - p1[1]):
            my += 0.026
        else:
            mx += 0.028
        ax.text(mx, my, label, ha="center", va="center", fontsize=fs,
                color=lcolor or color, zorder=4,
                bbox=dict(boxstyle="round,pad=0.22", fc="white", ec="none", alpha=0.93))


def new_ax(w=12, h=7):
    fig, ax = plt.subplots(figsize=(w, h))
    ax.set_xlim(0, 1)
    ax.set_ylim(0, 1)
    ax.axis("off")
    return fig, ax


def save(fig, name):
    path = os.path.join(OUT, name)
    fig.savefig(path, bbox_inches="tight", facecolor="white", pad_inches=0.28)
    plt.close(fig)
    print("saved:", name)


# ============================================================
# 图 1：SpringApplication.run() 九步全景
# ============================================================
def fig1():
    fig, ax = new_ax(12.5, 9.8)
    ax.text(0.5, 0.985, "SpringApplication.run() 启动全流程（Boot 3.2 实测）",
            ha="center", va="center", fontsize=15, fontweight="bold", color=C_MAIN)

    steps = [
        ("① 创建 SpringApplication 实例\n推断主类 · 推断应用类型（SERVLET / REACTIVE / NONE）",
         C_GRAY_L, C_GRAY),
        ("② 准备 Environment\n创建 ConfigurableEnvironment · 绑定命令行参数与配置源\n发布 ApplicationEnvironmentPreparedEvent",
         C_MAIN_L, C_MAIN),
        ("③ 创建 ApplicationContext\n创建 ServletWebServerApplicationContext\n发布 ApplicationContextInitializedEvent",
         C_MAIN_L, C_MAIN),
        ("④ 准备上下文 prepareContext\n执行 ApplicationContextInitializer · 加载 Bean 定义（组件扫描）\n发布 ApplicationPreparedEvent",
         C_ACCENT_L, C_ACCENT),
        ("⑤ 刷新容器 refresh()  ★核心阶段\nBean 定义注册后置处理器 → 配置类解析 → 自动装配\n→ BeanFactory 后置处理器 → 实例化单例 → 发布 ContextRefreshedEvent",
         "#fff2cc", "#bf9000"),
        ("⑥ afterRefresh()\n记录启动耗时 · 发布 ApplicationStartedEvent",
         C_GREEN_L, C_GREEN),
        ("⑦ callRunners()\n执行 CommandLineRunner → 执行 ApplicationRunner",
         C_PURPLE_L, C_PURPLE),
        ("⑧ 发布 ApplicationReadyEvent\n应用就绪，开始接受流量（ACCEPTING_TRAFFIC）",
         C_GREEN_L, C_GREEN),
    ]

    y = 0.895
    h = 0.095
    for text, fc, ec in steps:
        box(ax, 0.055, y, 0.89, h, text, fc, ec, fs=8.4,
            bold=text.startswith("⑤"))
        y -= (h + 0.015)
        if y > 0.12:
            arrow(ax, (0.50, y + 0.015), (0.50, y), "", lw=1.4)

    # 失败路径
    box(ax, 0.685, 0.045, 0.29, 0.072,
        "任一步骤抛异常\n→ handleRunFailure() → 发布 ApplicationFailedEvent",
        C_RED_L, C_RED, fs=8.0)

    save(fig, "01-run-flow.png")


# ============================================================
# 图 2：启动事件时序
# ============================================================
def fig2():
    fig, ax = new_ax(12, 7.6)
    ax.text(0.5, 0.968, "Spring Boot 启动事件时序：8 个关键节点",
            ha="center", va="center", fontsize=14.5, fontweight="bold", color=C_MAIN)

    events = [
        ("ApplicationStartingEvent", "run() 入口\nEnvironment 未就绪", 0.845, C_GRAY_L, C_GRAY),
        ("ApplicationEnvironmentPreparedEvent", "Environment 已就绪\nPropertySource 装配完成", 0.755, C_MAIN_L, C_MAIN),
        ("ApplicationContextInitializedEvent", "容器已创建\nBean 定义尚未加载", 0.665, C_MAIN_L, C_MAIN),
        ("ApplicationPreparedEvent", "上下文已 refresh\nBean 定义加载完毕", 0.575, C_ACCENT_L, C_ACCENT),
        ("ApplicationStartedEvent", "单例实例化完毕\nRunner 即将执行", 0.485, C_PURPLE_L, C_PURPLE),
        ("ContextRefreshedEvent", "容器 refresh 完成", 0.395, C_GREEN_L, C_GREEN),
        ("ApplicationReadyEvent", "应用就绪\n开始接受外部流量", 0.305, C_GREEN_L, C_GREEN),
        ("ApplicationFailedEvent", "启动失败（异常路径）", 0.145, C_RED_L, C_RED),
    ]

    # 时间轴
    ax.plot([0.16, 0.16], [0.115, 0.885], color=C_BORDER, lw=2.2, zorder=1)
    for name, desc, y, fc, ec in events:
        box(ax, 0.215, y - 0.038, 0.30, 0.076, name, fc, ec, fs=8.8, bold=True)
        box(ax, 0.55, y - 0.038, 0.41, 0.076, desc, "#fbfbfb", ec, fs=8.6)
        ax.add_patch(Circle((0.16, y), 0.011, facecolor=ec, edgecolor="white", lw=1.5, zorder=4))
        ax.text(0.135, y, f"{y:.3f}", ha="right", va="center", fontsize=7.6, color=C_GRAY)

    # 失败分支用虚线
    ax.plot([0.16, 0.16], [0.305, 0.215], color=C_RED, lw=1.4, ls="--", zorder=2)

    ax.text(0.5, 0.055,
            "业务初始化逻辑应放在 ApplicationReadyEvent（保证 Runner 已执行、Web 容器已就绪），"
            "而非 ContextRefreshedEvent",
            ha="center", va="center", fontsize=9.3, color=C_ACCENT, style="italic")

    save(fig, "02-event-sequence.png")


# ============================================================
# 图 3：容器 refresh() 十二步
# ============================================================
def fig3():
    fig, ax = new_ax(11.8, 7.8)
    ax.text(0.5, 0.968, "AbstractApplicationContext.refresh() 的 12 个步骤",
            ha="center", va="center", fontsize=14.5, fontweight="bold", color=C_MAIN)

    steps = [
        ("1. prepareRefresh()\n初始化属性源、校验必需属性\n记录启动时间戳", C_GRAY_L, C_GRAY),
        ("2. obtainFreshBeanFactory()\n获取 BeanFactory", C_GRAY_L, C_GRAY),
        ("3. prepareBeanFactory()\n设置类加载器、SpEL 解析器\n注册 ApplicationAwareProcessor 等", C_GRAY_L, C_GRAY),
        ("4. postProcessBeanFactory()\n★ 子类钩子：ServletWebServerApplicationContext\n在这里创建 WebServer", C_MAIN_L, C_MAIN),
        ("5. invokeBeanFactoryPostProcessors()\n★★ 关键步骤\n先执行 BeanDefinitionRegistryPostProcessor\n（ConfigurationClassPostProcessor 解析配置类与自动装配）\n再执行 BeanFactoryPostProcessor",
         "#fff2cc", "#bf9000"),
        ("6. registerBeanPostProcessors()\n注册所有 BeanPostProcessor\n（不实例化，但会提前创建它们）", C_ACCENT_L, C_ACCENT),
        ("7. initMessageSource()\n初始化国际化", C_GRAY_L, C_GRAY),
        ("8. initApplicationEventMulticaster()\n初始化事件广播器", C_GRAY_L, C_GRAY),
        ("9. onRefresh()\n★ 子类钩子：创建内嵌 Servlet 容器", C_MAIN_L, C_MAIN),
        ("10. registerListeners()\n注册 ApplicationListener\n（广播 ContextRefreshedEvent）", C_ACCENT_L, C_ACCENT),
        ("11. finishBeanFactoryInitialization()\n★ 实例化所有非懒加载单例\n执行 BeanPostProcessor 回调\n触发 @PostConstruct", C_GREEN_L, C_GREEN),
        ("12. finishRefresh()\n★ 启动 WebServer（Tomcat）\n发布 ContextRefreshedEvent\n启动生命周期处理器", "#fff2cc", "#bf9000"),
    ]

    x_positions = [0.035, 0.345, 0.655]
    y = 0.855
    for i, (text, fc, ec) in enumerate(steps):
        col = i % 3
        row = i // 3
        x = x_positions[col]
        yy = y - row * 0.20
        box(ax, x, yy - 0.115, 0.31, 0.175, text, fc, ec, fs=8.0,
            bold=("★" in text))
        if col < 2:
            arrow(ax, (x + 0.31, yy - 0.027), (x_positions[col + 1], yy - 0.027), "", lw=1.3)
        elif row < 3:
            arrow(ax, (x + 0.155, yy - 0.115), (x_positions[0] + 0.155, yy - 0.20), "", lw=1.3, rad=-0.12)

    save(fig, "03-refresh-steps.png")


# ============================================================
# 图 4：自动装配机制
# ============================================================
def fig4():
    fig, ax = new_ax(12, 7.4)
    ax.text(0.5, 0.968, "Spring Boot 3.x 自动装配机制全链路",
            ha="center", va="center", fontsize=14.5, fontweight="bold", color=C_MAIN)

    # 触发端
    box(ax, 0.03, 0.80, 0.24, 0.115, "@SpringBootApplication\n= @SpringBootConfiguration\n  + @ComponentScan\n  + @EnableAutoConfiguration",
        C_MAIN_L, C_MAIN, fs=8.4, bold=True)

    # 导入选择器
    arrow(ax, (0.27, 0.857), (0.34, 0.857), "", lw=1.6)
    box(ax, 0.34, 0.79, 0.25, 0.135, "AutoConfigurationImportSelector\n(ImportSelector)\n从 imports 文件读取候选类",
        C_ACCENT_L, C_ACCENT, fs=8.4)

    # imports 文件
    arrow(ax, (0.59, 0.857), (0.655, 0.857), "", lw=1.6)
    box(ax, 0.655, 0.79, 0.31, 0.135,
        "META-INF/spring/\n  org.springframework.boot.autoconfigure.\n  AutoConfiguration.imports",
        C_GRAY_L, C_GRAY, fs=7.6)

    # 条件评估
    arrow(ax, (0.465, 0.79), (0.465, 0.705), "", lw=1.6)
    box(ax, 0.30, 0.585, 0.33, 0.115, "条件评估（ConfigurationClassParser）\n@ConditionalOnClass / @ConditionalOnMissingBean\n@ConditionalOnProperty / @ConditionalOnBean",
        "#fff2cc", "#bf9000", fs=8.2, bold=True)

    # 结果
    arrow(ax, (0.63, 0.6425), (0.715, 0.6425), "", lw=1.6)
    box(ax, 0.715, 0.60, 0.26, 0.085, "匹配 → 注册 Bean 定义", C_GREEN_L, C_GREEN, fs=8.6, bold=True)
    box(ax, 0.715, 0.475, 0.26, 0.085, "不匹配 → 完全跳过\n（连 Bean 定义都不产生）", C_RED_L, C_RED, fs=8.6)

    # 结果分支
    arrow(ax, (0.845, 0.60), (0.845, 0.56), "", lw=1.5, color=C_GREEN)

    # 用户覆盖
    box(ax, 0.03, 0.475, 0.24, 0.085, "用户 @Configuration\n(组件扫描先于自动装配)", C_PURPLE_L, C_PURPLE, fs=8.4)
    arrow(ax, (0.27, 0.5175), (0.30, 0.60), "@ConditionalOnMissingBean\n感知到用户 Bean → 退让", color=C_PURPLE, fs=8.2, rad=0.15)

    # 条件注解列表
    ax.add_patch(FancyBboxPatch((0.03, 0.075), 0.94, 0.34,
                                boxstyle="round,pad=0.006,rounding_size=0.012",
                                linewidth=1.5, edgecolor=C_GRAY, facecolor="#fbfbfb", zorder=1))
    ax.text(0.06, 0.385, "常用条件注解", fontsize=10.5, fontweight="bold", color=C_MAIN)
    ax.text(0.06, 0.225,
            "@ConditionalOnClass          类路径存在某个类时生效（Starter 里用它做可选依赖）\n"
            "@ConditionalOnMissingClass    类路径不存在某个类时生效\n"
            "@ConditionalOnMissingBean     容器中没有同类型 Bean 时生效（★ 给用户留覆盖机会）\n"
            "@ConditionalOnBean            容器中存在某个 Bean 时生效\n"
            "@ConditionalOnProperty        配置项匹配时生效（如 demo.greeting.enabled=true）\n"
            "@ConditionalOnWebApplication  仅 Web 应用生效（Servlet / Reactive 区分）",
            ha="left", va="center", fontsize=8.5, color="#333333", linespacing=1.75)

    save(fig, "04-auto-configuration.png")


# ============================================================
# 图 5：Bean 生命周期
# ============================================================
def fig5():
    fig, ax = new_ax(11.8, 7.4)
    ax.text(0.5, 0.968, "Bean 的完整生命周期与介入点",
            ha="center", va="center", fontsize=14.5, fontweight="bold", color=C_MAIN)

    # 流水线
    stages = [
        ("实例化\nConstructor", 0.03, C_GRAY_L, C_GRAY),
        ("属性填充\nDependency Injection", 0.175, C_GRAY_L, C_GRAY),
        ("Aware 回调\n×8 个接口", 0.325, C_MAIN_L, C_MAIN),
        ("BeanPostProcessor\nBeforeInitialization", 0.475, C_ACCENT_L, C_ACCENT),
        ("初始化\n@PostConstruct", 0.625, C_GREEN_L, C_GREEN),
        ("BeanPostProcessor\nAfterInitialization", 0.775, C_ACCENT_L, C_ACCENT),
    ]
    for text, x, fc, ec in stages:
        box(ax, x, 0.70, 0.135, 0.115, text, fc, ec, fs=8.2)
    for i in range(len(stages) - 1):
        arrow(ax, (stages[i][1] + 0.135, 0.7575), (stages[i + 1][1], 0.7575), "", lw=1.4)

    # 使用与销毁
    box(ax, 0.30, 0.475, 0.40, 0.10, "使用中（单例常驻）", "#f7fbff", C_MAIN, fs=10, bold=True)
    arrow(ax, (0.50, 0.70), (0.50, 0.575), "", lw=1.5)
    box(ax, 0.30, 0.315, 0.40, 0.10, "销毁\n@PreDestroy / destroy-method", C_RED_L, C_RED, fs=9.2)
    arrow(ax, (0.50, 0.475), (0.50, 0.415), "", lw=1.5, color=C_RED)

    # AOP 代理说明
    box(ax, 0.775, 0.475, 0.195, 0.20,
        "★ AOP 代理在此创建\nAfterInitialization 返回\n非 null 对象即替换原 Bean",
        "#fff2cc", "#bf9000", fs=8.2)
    arrow(ax, (0.8425, 0.70), (0.8425, 0.675), "", lw=1.4, color="#bf9000")

    # Aware 接口清单
    ax.add_patch(FancyBboxPatch((0.03, 0.075), 0.50, 0.185,
                                boxstyle="round,pad=0.006,rounding_size=0.012",
                                linewidth=1.4, edgecolor=C_GRAY, facecolor="#fbfbfb", zorder=1))
    ax.text(0.055, 0.235, "Aware 回调顺序", fontsize=10, fontweight="bold", color=C_MAIN)
    ax.text(0.055, 0.145,
            "BeanNameAware → BeanClassLoaderAware → BeanFactoryAware\n"
            "→ EnvironmentAware → EmbeddedValueResolverAware\n"
            "→ ResourceLoaderAware → ApplicationEventPublisherAware\n"
            "→ MessageSourceAware → ApplicationContextAware",
            ha="left", va="center", fontsize=8.2, color="#333333", linespacing=1.7)

    # 扩展点对照
    ax.add_patch(FancyBboxPatch((0.56, 0.075), 0.41, 0.185,
                                boxstyle="round,pad=0.006,rounding_size=0.012",
                                linewidth=1.4, edgecolor=C_ACCENT, facecolor="#fffaf6", zorder=1))
    ax.text(0.585, 0.235, "扩展点对照", fontsize=10, fontweight="bold", color=C_ACCENT)
    ax.text(0.585, 0.145,
            "BeanFactoryPostProcessor → 改 Bean 定义（实例化前）\n"
            "BeanPostProcessor          → 改 Bean 实例（实例化中）\n"
            "两者都早于 @PostConstruct",
            ha="left", va="center", fontsize=8.4, color="#333333", linespacing=1.8)

    save(fig, "05-bean-lifecycle.png")


# ============================================================
# 图 6：扩展点全景
# ============================================================
def fig6():
    fig, ax = new_ax(12.2, 6.8)
    ax.text(0.5, 0.965, "Spring Boot 启动扩展点全景（按执行时机排列）",
            ha="center", va="center", fontsize=14.5, fontweight="bold", color=C_MAIN)

    # 分五个阶段列，每列一个色带标题 + 该阶段的扩展点
    stages = [
        (0.025, 0.185, "① Environment 准备阶段", C_GRAY, C_GRAY_L, [
            ("EnvironmentPostProcessor\nspring.factories 注册\n改 Environment（属性/Profile）", C_GRAY_L, C_GRAY),
        ]),
        (0.225, 0.185, "② 上下文准备阶段", C_MAIN, C_MAIN_L, [
            ("ApplicationContextInitializer\nspring.factories 注册\n改容器结构", C_MAIN_L, C_MAIN),
        ]),
        (0.425, 0.255, "③ 容器 refresh 阶段", "#bf9000", "#fff2cc", [
            ("BeanDefinitionRegistryPostProcessor\n注册 Bean 定义\n（最早，早于配置类解析）", C_MAIN_L, C_MAIN),
            ("ConfigurationClassPostProcessor\n★ Boot 内置\n解析 @Configuration + 自动装配", C_MAIN_L, C_MAIN),
            ("BeanFactoryPostProcessor\n改 Bean 定义属性\n（如 @Value 占位符替换）", C_MAIN_L, C_MAIN),
        ]),
        (0.695, 0.175, "④ Runner 阶段", C_PURPLE, C_PURPLE_L, [
            ("CommandLineRunner\nApplicationRunner\n启动后置任务，可注入任意 Bean", C_PURPLE_L, C_PURPLE),
        ]),
    ]

    for x, w, title, tc, bandc, items in stages:
        n = len(items)
        ih = 0.115
        gap = 0.02
        total = n * ih + (n - 1) * gap
        top = 0.80
        # 阶段标题
        ax.add_patch(FancyBboxPatch((x, top), w, 0.055,
                                    boxstyle="round,pad=0,rounding_size=0.008",
                                    linewidth=1.5, edgecolor=tc, facecolor=bandc, zorder=2))
        ax.text(x + w / 2, top + 0.0275, title, ha="center", va="center",
                fontsize=9.2, fontweight="bold", color=tc, zorder=3)
        # 扩展点卡片
        y = top - 0.075
        for text, fc, ec in items:
            box(ax, x, y - ih, w, ih, text, fc, ec, fs=7.6)
            y -= (ih + gap)

    # ⑤ 就绪阶段：底部横条
    ax.add_patch(FancyBboxPatch((0.025, 0.145), 0.155, 0.055,
                                boxstyle="round,pad=0,rounding_size=0.008",
                                linewidth=1.5, edgecolor=C_GREEN, facecolor=C_GREEN_L, zorder=2))
    ax.text(0.1025, 0.1725, "⑤ 就绪阶段", ha="center", va="center",
            fontsize=9.0, fontweight="bold", color=C_GREEN, zorder=3)
    box(ax, 0.025, 0.005, 0.155, 0.115, "ApplicationReadyEvent\n业务初始化放这里",
        C_GREEN_L, C_GREEN, fs=7.8)

    # 底部提示：ApplicationListener / BeanPostProcessor 的实际位置说明
    ax.add_patch(FancyBboxPatch((0.205, 0.005), 0.42, 0.155,
                                boxstyle="round,pad=0.006,rounding_size=0.01",
                                linewidth=1.3, edgecolor=C_ACCENT, facecolor="#fffaf6", zorder=1))
    ax.text(0.415, 0.128, "横跨多个阶段的扩展点", ha="center", fontsize=8.8,
            fontweight="bold", color=C_ACCENT)
    ax.text(0.415, 0.068,
            "BeanPostProcessor    在 Bean 实例化过程中介入\n"
            "ApplicationListener  可监听任意阶段的启动事件",
            ha="center", va="center", fontsize=7.8, color="#333333", linespacing=1.7)

    ax.text(0.5, 0.965 - 0.925,
            "", ha="center", va="center", fontsize=1)
    ax.text(0.83, 0.075,
            "选择原则：能用更晚的扩展点解决，\n就不要用更早的 —— 越早的扩展点越难调试，\n且可能破坏其他组件的预期",
            ha="center", va="center", fontsize=8.8, color=C_ACCENT, style="italic",
            linespacing=1.8)

    save(fig, "06-extension-points.png")


if __name__ == "__main__":
    fig1()
    fig2()
    fig3()
    fig4()
    fig5()
    fig6()
    print("ALL DONE")
