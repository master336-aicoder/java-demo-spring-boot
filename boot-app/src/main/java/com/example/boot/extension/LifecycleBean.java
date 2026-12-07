package com.example.boot.extension;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 普通 Bean 的完整生命周期观察者。
 *
 * <p><b>一个 Bean 的完整生命周期：</b></p>
 * <ol>
 *   <li><b>实例化</b> —— 构造器执行（此时依赖还未注入，字段都是 null）；</li>
 *   <li><b>属性填充</b> —— 依赖注入（{@code @Autowired} / 构造器注入 / setter）；</li>
 *   <li><b>Aware 回调</b> —— {@code BeanNameAware} → {@code BeanClassLoaderAware}
 *       → {@code BeanFactoryAware} → {@code EnvironmentAware}
 *       → {@code EmbeddedValueResolverAware} → {@code ResourceLoaderAware}
 *       → {@code ApplicationEventPublisherAware} → {@code MessageSourceAware}
 *       → {@code ApplicationContextAware}；</li>
 *   <li><b>BeanPostProcessor#postProcessBeforeInitialization}</b>；</li>
 *   <li><b>初始化</b> —— {@code @PostConstruct} / {@code init-method}；</li>
 *   <li><b>BeanPostProcessor#postProcessAfterInitialization}</b>
 *       （<b>AOP 代理在这里创建</b>）；</li>
 *   <li><b>使用中</b>；</li>
 *   <li><b>销毁</b> —— {@code @PreDestroy} / {@code destroy-method}。</li>
 * </ol>
 *
 * <p>本类实现 {@code ApplicationContextAware} 来观察 Aware 回调的时机，
 * 这是理解"为什么 {@code @PostConstruct} 里能拿到 Environment"的关键。</p>
 */
@Component
public class LifecycleBean implements org.springframework.context.ApplicationContextAware {

    private static final Logger log = LoggerFactory.getLogger(LifecycleBean.class);

    private org.springframework.context.ConfigurableApplicationContext applicationContext;

    private String injectedValue;

    /**
     * 步骤 1：实例化 —— 构造器。
     */
    public LifecycleBean() {
        log.info("[生命周期] 1. 实例化：构造器执行（依赖尚未注入）");
    }

    /**
     * 步骤 2：属性填充 —— setter 注入。
     *
     * <p>注意 setter 注入发生在构造器之后，
     * 因此构造器中不能依赖被注入的字段。</p>
     *
     * <p>这里注入的是配置属性类的属性值（{@code app.lifecycle.injected-value}），
     * 演示"配置 → 配置属性 Bean → 业务 Bean"的完整链路。</p>
     */
    @org.springframework.beans.factory.annotation.Autowired
    public void setInjectedValue(com.example.boot.config.AppLifecycleProperties properties) {
        this.injectedValue = properties.getInjectedValue();
        log.info("[生命周期] 2. 属性填充：setter 注入完成，injectedValue={}", this.injectedValue);
    }

    /**
     * 步骤 3：Aware 回调之一 —— ApplicationContextAware。
     *
     * <p>注意接口签名固定为 {@code ApplicationContext}，
     * 不能收窄成 {@code ConfigurableApplicationContext}（那会破坏 {@code @Override}）。
     * 需要调用 {@code getBeanFactory()} 等 Configurable 专属方法时，
     * 在方法体内向下转型即可。</p>
     */
    @Override
    public void setApplicationContext(org.springframework.context.ApplicationContext ctx)
            throws org.springframework.beans.BeansException {
        this.applicationContext = (org.springframework.context.ConfigurableApplicationContext) ctx;
        log.info("[生命周期] 3. Aware 回调：ApplicationContextAware，"
                        + "此时 Bean 定义数={}，容器类型={}",
                this.applicationContext.getBeanDefinitionCount(),
                this.applicationContext.getClass().getSimpleName());
    }

    /**
     * 步骤 5：初始化 —— {@code @PostConstruct}。
     *
     * <p>此时属性已填充、Aware 已回调，
     * 可以安全地使用注入的依赖与 ApplicationContext。</p>
     */
    @PostConstruct
    public void init() {
        log.info("[生命周期] 5. 初始化：@PostConstruct 执行，"
                        + "可访问 Environment: server.port={}",
                applicationContext.getEnvironment().getProperty("server.port"));
    }

    /**
     * 步骤 8：销毁 —— {@code @PreDestroy}。
     */
    @PreDestroy
    public void destroy() {
        log.info("[生命周期] 8. 销毁：@PreDestroy 执行");
    }
}
