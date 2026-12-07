package com.example.boot.extension;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.ResourceLoaderAware;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

/**
 * Bean 定义注册后置处理器（BeanDefinitionRegistryPostProcessor）。
 *
 * <p><b>执行时机：</b>容器 {@code refresh()} 阶段的
 * {@code invokeBeanFactoryPostProcessors()} 中，且在普通
 * {@code BeanFactoryPostProcessor} <b>之前</b>执行。</p>
 *
 * <p><b>能做什么：</b>直接向 {@link BeanDefinitionRegistry} 注册新的 Bean 定义。
 * 这是 Spring Boot 生态里大量"动态注册 Bean"的实现基础，
 * 例如 MyBatis 的 MapperScan、Dubbo 的 ReferenceAnnotationBeanPostProcessor 等。</p>
 *
 * <p><b>为什么它比普通 BeanFactoryPostProcessor 更早：</b>
 * Spring Framework 明确规定：所有 {@code BeanDefinitionRegistryPostProcessor}
 * 先执行完，{@code ConfigurationClassPostProcessor}（负责解析 {@code @Configuration}
 * 与自动装配）作为其中之一完成配置类解析后，才会执行普通的
 * {@code BeanFactoryPostProcessor}。</p>
 *
 * <p><b>实现接口说明：</b></p>
 * <ul>
 *   <li>{@link BeanDefinitionRegistryPostProcessor} —— 核心接口，
 *       有 {@code postProcessBeanDefinitionRegistry}（注册阶段）
 *       和 {@code postProcessBeanFactory}（后置阶段）两个方法；</li>
 *   <li>{@link EnvironmentAware} —— 拿到 Environment，
 *       这样才能根据配置决定注册什么；</li>
 *   <li>{@link ResourceLoaderAware} —— 拿到资源加载器，可读取外部配置。</li>
 * </ul>
 */
@Component
public class DemoBeanDefinitionRegistryPostProcessor
        implements BeanDefinitionRegistryPostProcessor, EnvironmentAware, ResourceLoaderAware {

    private static final Logger log = LoggerFactory.getLogger(DemoBeanDefinitionRegistryPostProcessor.class);

    private Environment environment;

    private ResourceLoader resourceLoader;

    /**
     * 阶段 1：注册 Bean 定义。
     *
     * <p>此时 {@code @Configuration} 类还没被解析，
     * 所以拿不到用户定义的 Bean 信息。</p>
     */
    @Override
    public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) {
        log.info("[BeanDefinitionRegistryPostProcessor] 阶段1 注册前，"
                        + "已有 Bean 定义数={}，activeProfiles={}",
                registry.getBeanDefinitionCount(),
                java.util.Arrays.toString(environment.getActiveProfiles()));

        // 注册一个运行时动态产生的 Bean 定义
        BeanDefinition definition = new org.springframework.beans.factory.support.RootBeanDefinition(
                DynamicBean.class);
        definition.setLazyInit(false);
        registry.registerBeanDefinition("dynamicBeanRegisteredByPostProcessor", definition);

        log.info("[BeanDefinitionRegistryPostProcessor] 阶段1 注册后，Bean 定义数={}",
                registry.getBeanDefinitionCount());
    }

    /**
     * 阶段 2：所有 Bean 定义注册完毕、{@code @Configuration} 已解析后。
     *
     * <p>此时可以拿到完整的 Bean 定义信息，
     * {@code ConfigurationClassPostProcessor} 已经处理完了自动装配。</p>
     */
    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        int count = beanFactory.getBeanDefinitionCount();
        boolean autoConfigPresent = beanFactory.containsBeanDefinition(
                "com.example.starter.autoconfigure.GreetingAutoConfiguration");
        // 注意：按类型查找 Bean 时用 getBeanNamesForType(Type)，
        // 不要加 allowEagerInit=false 参数 —— 那会触发对未实例化 FactoryBean 的解析，
        // 对 Boot 的特殊 Bean（如 ContextId）会抛 NoSuchBeanDefinitionException。
        int autoConfigCount = beanFactory.getBeanNamesForType(
                org.springframework.boot.autoconfigure.AutoConfiguration.class).length;
        log.info("[BeanDefinitionRegistryPostProcessor] 阶段2，Bean 定义总数={}，"
                        + "自定义 Starter 自动配置是否已注册={}，AutoConfiguration 类型 Bean 数={}",
                count, autoConfigPresent, autoConfigCount);
    }

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void setResourceLoader(ResourceLoader resourceLoader) {
        this.resourceLoader = resourceLoader;
    }

    /**
     * 由 Bean 定义注册器动态创建的 Bean。
     */
    public static class DynamicBean {
        public DynamicBean() {
            log.info("[DynamicBean] 实例化（由 BeanDefinitionRegistryPostProcessor 动态注册）");
        }
    }
}
