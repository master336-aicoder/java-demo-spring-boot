package com.example.boot.extension;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

/**
 * Bean 后置处理器（BeanPostProcessor）。
 *
 * <p><b>执行时机：</b>Bean <b>实例化之后</b>、初始化之前/之后，
 * 属于容器 {@code refresh()} 中 {@code registerBeanPostProcessors()} 阶段注册的后置处理器。</p>
 *
 * <p><b>能做什么：</b>在 Bean 生命周期的关键节点插入逻辑，
 * 例如 {@code @Autowired} 注入前的处理、AOP 代理的创建（{@code AbstractAutoProxyCreator}）。</p>
 *
 * <p><b>接口的两个方法：</b></p>
 * <ul>
 *   <li>{@code postProcessBeforeInitialization} —— 初始化<b>前</b>
 *       （{@code @PostConstruct} 之前），返回 null 表示不替换 Bean；</li>
 *   <li>{@code postProcessAfterInitialization} —— 初始化<b>后</b>
 *       （{@code @PostConstruct} 之后），<b>返回非 null 对象会替换掉原 Bean</b>，
 *       这正是 AOP 代理的创建点。</li>
 * </ul>
 *
 * <p><b>注意：</b>实现 {@code BeanPostProcessor} 的 Bean 本身会被<b>提前实例化</b>，
 * 且其依赖的 Bean 也会被提前创建 —— 所以它<b>不应依赖任何业务 Bean</b>，
 * 否则会导致那些 Bean 无法享受正常的生命周期回调（如 AOP 代理）。</p>
 */
@Component
public class DemoBeanPostProcessor implements BeanPostProcessor {

    private static final Logger log = LoggerFactory.getLogger(DemoBeanPostProcessor.class);

    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) throws BeansException {
        if (isInteresting(beanName)) {
            log.info("[BeanPostProcessor] 初始化前: beanName={}, class={}",
                    beanName, bean.getClass().getSimpleName());
        }
        return bean;
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        if (isInteresting(beanName)) {
            log.info("[BeanPostProcessor] 初始化后: beanName={}, class={}",
                    beanName, bean.getClass().getSimpleName());
        }
        // 返回 null 表示不替换；这里保持原对象
        return bean;
    }

    /**
     * 只对关心的 Bean 打日志，避免刷屏。
     */
    private boolean isInteresting(String beanName) {
        return beanName.startsWith("demo") || beanName.contains("greeting");
    }
}
