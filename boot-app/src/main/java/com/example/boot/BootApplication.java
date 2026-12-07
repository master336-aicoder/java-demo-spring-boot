package com.example.boot;

import com.example.boot.extension.StartupEventListener;
import com.example.boot.extension.StartupStepAnalyzer;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.metrics.buffering.BufferingApplicationStartup;
import org.springframework.boot.context.metrics.buffering.StartupTimeline;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;

import java.util.Map;

/**
 * Spring Boot 启动入口。
 *
 * <p><b>启动的本质</b>：{@code SpringApplication.run()} 内部做了 9 件大事，
 * 完整流程见 {@code docs/spring-boot-principles.md} 的时序图。</p>
 *
 * <p><b>★ 一个必须理解的点：</b>本类<b>没有</b>使用
 * {@code @SpringBootApplication} 的默认行为，而是用代码显式装配启动过程，
 * 以便观察每一步。</p>
 *
 * <p>但即便如此，类上<b>仍然必须</b>标注 {@code @SpringBootApplication}，
 * 因为它承担了两个不可省略的职责：</p>
 * <ol>
 *   <li>{@code @ComponentScan} —— 扫描 {@code com.example.boot} 包下的组件；</li>
 *   <li>{@code @EnableAutoConfiguration} —— <b>开启自动装配</b>，
 *       没有它就不会注册 {@code TomcatServletWebServerFactory}，
 *       启动直接失败并报：</li>
 * </ol>
 * <pre>
 *   No qualifying bean of type 'ServletWebServerFactory' available
 * </pre>
 *
 * <p>换句话说：<b>自动装配不是"自动发生的魔法"，而是 {@code @EnableAutoConfiguration}
 * 这个注解显式触发的结果</b>。</p>
 */
@SpringBootApplication
public class BootApplication {

    public static void main(String[] args) {
        // 1. 创建 SpringApplication 实例（此时尚未创建容器）
        SpringApplication application = new SpringApplication(BootApplication.class);

        // 2. 关闭 Banner（也可在 application.yml 中用 spring.main.banner-mode=off 控制）
        application.setBannerMode(org.springframework.boot.Banner.Mode.OFF);

        // 3. 条件评估报告通过配置开启（application.yml 中的 debug: true），
        //    等价于命令行 --debug
        //    注意：SpringApplication 没有 setDebug(boolean) 方法（实测踩坑）

        // 4. 采集启动步骤耗时（Spring Boot 3.x 提供）
        //    注意：必须在 run() 之前设置，且不能做成 @Component（组件扫描时已晚）
        BufferingApplicationStartup applicationStartup = new BufferingApplicationStartup(4096);
        application.setApplicationStartup(applicationStartup);

        // 5. 注册监听启动事件的监听器（通过 ApplicationListener 接口）
        application.addListeners(new StartupEventListener());

        // 6. 设置默认属性：优先级最低，会被命令行参数、环境变量、配置文件覆盖
        application.setDefaultProperties(Map.of(
                "demo.greeting.names[0]", "default-from-code",
                "app.boot.marker", "set-by-SpringApplication"));

        // 7. 启动！
        ConfigurableApplicationContext context = application.run(args);

        // 8. 打印启动耗时明细
        StartupTimeline timeline = applicationStartup.getBufferedTimeline();
        new StartupStepAnalyzer().dump(timeline);

        // 9. 打印上下文摘要（启动完成后）
        Environment env = context.getEnvironment();
        System.out.println("========== 启动完成 ==========");
        System.out.println("应用名       : " + env.getProperty("spring.application.name"));
        System.out.println("Web 端口     : " + env.getProperty("server.port"));
        System.out.println("环境 profile : " + java.util.Arrays.toString(env.getActiveProfiles()));
        System.out.println("默认属性生效 : " + env.getProperty("app.boot.marker"));
        System.out.println("Bean 定义总数: " + context.getBeanDefinitionCount());
        System.out.println("==============================");
    }
}
