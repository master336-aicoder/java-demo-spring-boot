package com.example.boot.extension;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.stereotype.Component;

/**
 * Bean 工厂后置处理器（BeanFactoryPostProcessor）。
 *
 * <p><b>执行时机：</b>容器 {@code refresh()} 阶段的
 * {@code invokeBeanFactoryPostProcessors()} 中，
 * 在所有 {@code BeanDefinitionRegistryPostProcessor} 执行完、
 * {@code ConfigurationClassPostProcessor} 解析完配置类之后。</p>
 *
 * <p><b>能做什么：</b><b>修改</b>已注册的 Bean 定义，而不是注册新的。
 * 典型用途：</p>
 * <ul>
 *   <li>改 Bean 的作用域、懒加载标记、init/destroy 方法；</li>
 *   <li>替换 Bean 定义中的属性值（如把占位符替换成真实值）；</li>
 *   <li>在 {@code @Configuration} 类解析后、实例化前做最后调整。</li>
 * </ul>
 *
 * <p><b>与 {@code BeanPostProcessor} 的区别：</b></p>
 * <table border="1">
 *   <caption>两者对比</caption>
 *   <tr><th></th><th>BeanFactoryPostProcessor</th><th>BeanPostProcessor</th></tr>
 *   <tr><td>作用对象</td><td>Bean 定义（元数据）</td><td>Bean 实例</td></tr>
 *   <tr><td>执行时机</td><td>实例化之前</td><td>实例化过程中/之后</td></tr>
 *   <tr><td>典型实现</td><td>PropertySourcesPlaceholderConfigurer</td>
 *       <td>AutowiredAnnotationBeanPostProcessor</td></tr>
 * </table>
 */
@Component
public class DemoBeanFactoryPostProcessor implements BeanFactoryPostProcessor {

    private static final Logger log = LoggerFactory.getLogger(DemoBeanFactoryPostProcessor.class);

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        log.info("[BeanFactoryPostProcessor] 开始处理，此时 Bean 定义总数={}", beanFactory.getBeanDefinitionCount());

        // 演示：修改一个已存在的 Bean 定义 —— 把懒加载关掉
        //
        // 注意：这里必须用 getBeanDefinitionNames() 遍历 Bean 名字，
        // 而不是 getBeanNamesForType(Object.class, true, false)。
        // 后者在 allowEagerInit=false 时会尝试解析尚未实例化的 FactoryBean，
        // 对 Boot 注册的某些特殊 Bean（如 ContextId）会抛
        // NoSuchBeanDefinitionException。
        for (String name : beanFactory.getBeanDefinitionNames()) {
            BeanDefinition definition = beanFactory.getBeanDefinition(name);
            if (definition.isLazyInit()) {
                log.info("[BeanFactoryPostProcessor] Bean '{}' 原本是懒加载，改为立即初始化", name);
                definition.setLazyInit(false);
            }
        }

        // 统计自动装配的类
        String[] autoConfigs = beanFactory.getBeanNamesForType(
                org.springframework.boot.autoconfigure.AutoConfiguration.class);
        log.info("[BeanFactoryPostProcessor] 容器中 AutoConfiguration 类型的 Bean 共 {} 个: {}",
                autoConfigs.length, java.util.Arrays.toString(autoConfigs));
    }
}
