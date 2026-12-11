package com.tradesphere.tradingservice.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@EnableAsync
@Slf4j
public class AsyncConfig implements AsyncConfigurer {

    public static final String DEFAULT_ASYNC_EXECUTOR = "applicationTaskExecutor";
    public static final String TRADING_EVENT_EXECUTOR = "tradingEventExecutor";

    @Bean(name = DEFAULT_ASYNC_EXECUTOR)
    public ThreadPoolTaskExecutor applicationTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("async-default-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        return executor; // Spring calls initialize() and shutdown() automatically
    }

    @Bean(name = TRADING_EVENT_EXECUTOR)
    public ThreadPoolTaskExecutor tradingEventExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(5);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("trading-event-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        return executor; // Spring calls initialize() and shutdown() automatically
    }

    /*
     * Explicitly defines the default executor for plain @Async methods invoked without a qualifier.
     * With multiple Executor beans and no @Primary or "taskExecutor" bean in the context,
     * unqualified @Async silently falls back to Spring Framework's SimpleAsyncTaskExecutor,
     * spawning a new unbounded platform thread per invocation (even when virtual threads are
     * enabled in Spring Boot).
     */
    @Override
    public Executor getAsyncExecutor() {
        // Returns the existing singleton bean via CGLIB proxy
        return applicationTaskExecutor();
    }

    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (ex, method, params) ->
                log.error("Uncaught async error in method {} with params {}: {}",
                        method.getName(), params, ex.getMessage(), ex);
    }
}
