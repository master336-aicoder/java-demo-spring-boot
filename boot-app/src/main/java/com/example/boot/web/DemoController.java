package com.example.boot.web;

import com.example.starter.GreetingService;
import org.springframework.boot.web.context.WebServerApplicationContext;
import org.springframework.context.ApplicationContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 演示 Web 层接口，用于验证容器类型与 Web 服务器启动时机。
 */
@RestController
public class DemoController {

    private final GreetingService greetingService;

    private final ApplicationContext applicationContext;

    public DemoController(GreetingService greetingService, ApplicationContext applicationContext) {
        this.greetingService = greetingService;
        this.applicationContext = applicationContext;
    }

    /**
     * 问候接口：验证自定义 Starter 的自动装配生效。
     */
    @GetMapping("/api/greet")
    public Map<String, Object> greet(@RequestParam(value = "name", defaultValue = "Spring Boot") String name) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("message", greetingService.greet(name));
        result.put("all", greetingService.greetAll());
        result.put("prefix", greetingService.getProperties().getPrefix());
        result.put("suffix", greetingService.getProperties().getSuffix());
        return result;
    }

    /**
     * 返回容器的类型信息，验证 Web 容器何时真正启动。
     */
    @GetMapping("/api/container")
    public Map<String, Object> container() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("contextClass", applicationContext.getClass().getName());
        result.put("isWebServerContext", applicationContext instanceof WebServerApplicationContext);
        if (applicationContext instanceof WebServerApplicationContext webCtx) {
            result.put("webServerClass", webCtx.getWebServer().getClass().getName());
            result.put("webServerPort", webCtx.getWebServer().getPort());
        }
        result.put("beanDefinitionCount", applicationContext.getBeanDefinitionCount());
        return result;
    }
}
