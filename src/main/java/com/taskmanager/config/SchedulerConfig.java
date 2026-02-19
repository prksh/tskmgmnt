package com.taskmanager.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import java.util.concurrent.Executors;

/**
 * Configures a ThreadPoolTaskScheduler backed by Java 21 virtual threads.
 *
 * ThreadPoolTaskScheduler itself manages trigger/cron bookkeeping; the
 * actual task Runnables are dispatched to a virtual-thread executor so
 * each execution runs on a lightweight virtual thread.
 */
@Configuration
public class SchedulerConfig {

    @Value("${task.scheduler.pool-size:10}")
    private int poolSize;

    @Bean
    public ThreadPoolTaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(poolSize);
        scheduler.setThreadNamePrefix("task-scheduler-");
        // Wrap each submitted Runnable so it executes on a virtual thread
        scheduler.setTaskDecorator(runnable ->
                () -> Thread.ofVirtual().name("vt-task-runner").start(runnable)
        );
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(30);
        scheduler.initialize();
        return scheduler;
    }
}
