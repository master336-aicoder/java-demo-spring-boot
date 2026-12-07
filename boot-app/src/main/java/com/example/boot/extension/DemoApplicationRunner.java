package com.example.boot.extension;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 启动后置 Runner。
 *
 * <p><b>执行时机：</b>在 {@code ApplicationReadyEvent} 发布<b>之前</b>，
 * 也就是 {@code SpringApplication.callRunners()} 阶段。</p>
 *
 * <p><b>两种 Runner 的区别：</b></p>
 * <ul>
 *   <li>{@link CommandLineRunner} —— 参数是 {@code String[]}，
 *       直接拿到原始命令行参数（如 {@code --server.port=8080}）；</li>
 *   <li>{@link ApplicationRunner} —— 参数是 {@link ApplicationArguments}，
 *       已解析为"选项名 → 值"的结构，处理非 {@code --key=value} 形式的参数更方便。</li>
 * </ul>
 *
 * <p><b>执行顺序：</b>两者都按 {@code @Order} / {@code Ordered} 排序，
 * 数值小的先执行。如果同时实现两个接口，<b>先执行 {@code CommandLineRunner}</b>。</p>
 *
 * <p><b>典型用途：</b>启动后预热缓存、注册到注册中心、启动定时任务、
 * 校验必要配置是否齐全。</p>
 */
@Component
@Order(1)
public class DemoApplicationRunner implements ApplicationRunner, CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoApplicationRunner.class);

    private final com.example.starter.GreetingService greetingService;

    public DemoApplicationRunner(com.example.starter.GreetingService greetingService) {
        this.greetingService = greetingService;
    }

    /**
     * ApplicationRunner：拿到已解析的参数。
     */
    @Override
    public void run(ApplicationArguments args) {
        log.info("[ApplicationRunner] 启动参数: {}", args.getOptionNames());
        log.info("[ApplicationRunner] 非选项参数: {}", args.getNonOptionArgs());
        log.info("[ApplicationRunner] 端口参数值: {}", args.getOptionValues("server.port"));
    }

    /**
     * CommandLineRunner：拿到原始命令行数组。
     */
    @Override
    public void run(String... args) {
        log.info("[CommandLineRunner] 原始命令行参数: {}", java.util.Arrays.toString(args));
        log.info("[CommandLineRunner] Starter 生成的问候语: {}", greetingService.greetAll());
    }
}
