package com.example.sys.module.ai.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/** AI 流式对话使用的独立线程池，避免占用 Web 容器线程。 */
@Configuration
public class AiExecutorConfig {

    @Bean(name = "aiTaskExecutor")
    public ThreadPoolTaskExecutor aiTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(16);
        executor.setQueueCapacity(64);
        executor.setThreadNamePrefix("ai-chat-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.initialize();
        return executor;
    }

    /**
     * AI 工具审计专用线程池：与流式对话池（aiTaskExecutor）物理隔离。
     * <p>流式对话会长时间独占一个线程直到整段对话结束，若审计任务与其共用一池，
     * 高并发时审计会被积压/拒绝、甚至连累对话本身。故独立成池，并采用：
     * <ul>
     *   <li>大队列（1000）吸收突发；</li>
     *   <li>{@link ThreadPoolExecutor.CallerRunsPolicy}——极端饱和时由调用线程兜底同步执行，
     *       绝不丢审计、也不向调用方抛 {@code TaskRejectedException}。</li>
     * </ul>
     */
    @Bean(name = "aiAuditExecutor")
    public ThreadPoolTaskExecutor aiAuditExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(1000);
        executor.setThreadNamePrefix("ai-audit-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.initialize();
        return executor;
    }
}
