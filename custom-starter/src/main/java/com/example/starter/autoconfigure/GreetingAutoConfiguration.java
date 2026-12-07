package com.example.starter.autoconfigure;

import com.example.starter.GreetingService;
import com.example.starter.properties.GreetingProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * 自定义 Starter 的自动装配入口。
 *
 * <p><b>Spring Boot 3.x 的关键变化：</b>自动配置类不再通过
 * {@code spring.factories} 的 {@code EnableAutoConfiguration} 键注册，
 * 而是通过 {@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}
 * 这个独立文件声明（见本模块 resources 目录）。</p>
 *
 * <p><b>三个核心注解：</b></p>
 * <ol>
 *   <li>{@link AutoConfiguration} —— 标记这是一个自动配置类。
 *       它是 {@code @Configuration(proxyBeanMethods = false)} 的元注解，
 *       目的是<b>减少代理开销</b>：自动配置类之间的方法调用不会被 CGLIB 代理拦截。</li>
 *   <li>{@link EnableConfigurationProperties} —— 让配置属性类被注册为 Bean
 *       并完成类型安全绑定。</li>
 *   <li>{@link ConditionalOnMissingBean} —— "用户自定义了同类型 Bean 就不创建我的"。
 *       这是 Starter 最重要的约定：<b>永远给用户留覆盖的机会</b>。</li>
 * </ol>
 *
 * <p><b>条件注解的求值时机：</b>所有 {@code @Conditional...} 注解都在
 * <b>Bean 定义注册阶段</b>（ConfigurationClassPostProcessor 处理配置类时）被求值，
 * 而不是 Bean 实例化时。这意味着被条件排除的自动配置类，
 * 其中的 Bean 定义<b>根本不会进入容器</b>，不会产生任何实例化开销。</p>
 */
@AutoConfiguration
@EnableConfigurationProperties(GreetingProperties.class)
@ConditionalOnProperty(prefix = "demo.greeting", name = "enabled", havingValue = "true", matchIfMissing = true)
public class GreetingAutoConfiguration {

    private static final Logger log = LoggerFactory.getLogger(GreetingAutoConfiguration.class);

    /**
     * 注册核心业务 Bean。
     *
     * <p>{@code @ConditionalOnMissingBean} 的判断依据是：
     * 在<b>当前已加载的 Bean 定义</b>中，是否存在同类型（或同类型+同名称）的 Bean。</p>
     * <p>注意执行顺序：用户自己的 {@code @Configuration}（通过 {@code @ComponentScan}
     * 扫描得到）与自动配置类（通过 {@code @Import} 导入）之间，
     * <b>自动配置的注册总是靠后</b>的，因此 {@code @ConditionalOnMissingBean}
     * 能正确感知到用户定义的 Bean。</p>
     */
    @Bean
    @ConditionalOnMissingBean
    public GreetingService greetingService(GreetingProperties properties) {
        log.info("[自动装配] 创建 GreetingService，prefix={}, suffix={}, names={}",
                properties.getPrefix(), properties.getSuffix(), properties.getNames());
        return new GreetingService(properties);
    }
}
