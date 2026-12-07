package com.example.boot.extension;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * 上下文初始化器（ApplicationContextInitializer）。
 *
 * <p><b>执行时机：</b>容器创建之后、{@code refresh()} 之前，
 * 即 {@code prepareContext()} 阶段。这个时机比
 * {@link org.springframework.context.ApplicationContextInitializer}
 * 更"早"，容器还是空的。</p>
 *
 * <p><b>能做什么：</b>在 Bean 定义加载之前对容器做预处理，例如：</p>
 * <ul>
 *   <li>注册额外的 PropertySource（此时 Environment 已就绪，但上下文还没 refresh）；</li>
 *   <li>给容器设置 {@code ApplicationContextInitializer} 级别的 BeanFactory 定制；</li>
 *   <li>添加 {@code ApplicationListener}。</li>
 * </ul>
 *
 * <p><b>与 EnvironmentPostProcessor 的区别：</b></p>
 * <table border="1">
 *   <caption>两者对比</caption>
 *   <tr><th></th><th>EnvironmentPostProcessor</th><th>ApplicationContextInitializer</th></tr>
 *   <tr><td>作用对象</td><td>Environment</td><td>ApplicationContext</td></tr>
 *   <tr><td>注册方式</td><td>spring.factories</td><td>spring.factories</td></tr>
 *   <tr><td>典型用途</td><td>改配置值/加 Profile</td><td>改容器结构</td></tr>
 * </table>
 *
 * <p>本类通过 {@code @Component} + {@code spring.factories} 双重注册：
 * {@code @Component} 让它被组件扫描到，{@code spring.factories} 让它
 * 在上下文 refresh 之前就参与初始化。</p>
 */
@Component
public class DemoContextInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    private static final Logger log = LoggerFactory.getLogger(DemoContextInitializer.class);

    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
        Environment env = applicationContext.getEnvironment();
        log.info("[ApplicationContextInitializer] 容器初始化：class={}, id={}, activeProfiles={}, "
                        + "此时 Bean 定义数={}",
                applicationContext.getClass().getSimpleName(),
                applicationContext.getId(),
                java.util.Arrays.toString(env.getActiveProfiles()),
                applicationContext.getBeanDefinitionCount());
    }
}
