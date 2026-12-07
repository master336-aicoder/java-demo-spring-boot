package com.example.boot;

import com.example.boot.extension.DemoBeanDefinitionRegistryPostProcessor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ConfigurableApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 启动流程集成测试。
 *
 * <p>验证几件在真实启动中才能观察到的行为：</p>
 * <ul>
 *   <li>容器类型确实是 Web 容器上下文；</li>
 *   <li>Bean 定义注册后置处理器动态注册的 Bean 确实存在于容器中；</li>
 *   <li>自定义 Starter 的自动装配生效；</li>
 *   <li>Environment 中自定义 PropertySource 生效。</li>
 * </ul>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class StartupFlowTests {

    @Autowired
    private ConfigurableApplicationContext context;

    @Test
    void 上下文应该是Web容器上下文() {
        assertThat(context).isInstanceOf(
                org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext.class);
    }

    @Test
    void 动态注册的Bean应该存在() {
        assertThat(context.containsBean("dynamicBeanRegisteredByPostProcessor")).isTrue();
        assertThat(context.getBean("dynamicBeanRegisteredByPostProcessor"))
                .isInstanceOf(DemoBeanDefinitionRegistryPostProcessor.DynamicBean.class);
    }

    @Test
    void 自定义Starter应该完成自动装配() {
        assertThat(context.getBean(com.example.starter.GreetingService.class)).isNotNull();
        assertThat(context.getBean(com.example.starter.GreetingService.class).greet("x"))
                .startsWith("Hello");
    }

    @Test
    void EnvironmentPostProcessor注入的属性应该生效() {
        assertThat(context.getEnvironment().getProperty("demo.env.post-processed"))
                .isEqualTo("true");
    }

    @Test
    void profile专属配置应该覆盖通用配置() {
        // application-dev.yml 覆盖了 application.yml 的 demo.greeting.prefix
        assertThat(context.getEnvironment().getProperty("demo.greeting.prefix"))
                .isEqualTo("Hello");
        assertThat(context.getEnvironment().getProperty("app.profile-specific.value"))
                .isEqualTo("来自 application-dev.yml");
    }
}
