package com.taskmanager.service;

import com.taskmanager.factory.TasksFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Bridges task type + JSON args to a concrete Runnable via TasksFactory.
 */
@Component
public class TaskExecutor {

    private static final Logger log = LoggerFactory.getLogger(TaskExecutor.class);

    private final TasksFactory tasksFactory;

    public TaskExecutor(TasksFactory tasksFactory) {
        this.tasksFactory = tasksFactory;
    }

    public Runnable execute(int taskId, String taskType, String taskArgsJson) {
        log.debug("TaskExecutor.execute() - taskId={}, taskType={}", taskId, taskType);
        return tasksFactory.getInstance(taskId, taskType, taskArgsJson);
    }
}
