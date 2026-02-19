package com.taskmanager.factory;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskmanager.pojo.Tsk001;
import com.taskmanager.pojo.Tsk002;
import com.taskmanager.runner.TaskToRun001;
import com.taskmanager.runner.TaskToRun002;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Factory that maps a taskType string + JSON args to the correct Runnable.
 * Uses Jackson ObjectMapper to deserialize JSON into the typed POJO.
 */
@Component
public class TasksFactory {

    private static final Logger log = LoggerFactory.getLogger(TasksFactory.class);

    private final ObjectMapper objectMapper;

    public TasksFactory(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Returns an instantiated Runnable ready to be scheduled.
     *
     * @param taskId       the database ID of the Task entity
     * @param taskType     task type name (e.g. "TASK_TYPE_001")
     * @param taskArgsJson JSON string of argument values
     * @return configured Runnable
     */
    public Runnable getInstance(int taskId, String taskType, String taskArgsJson) {
        log.debug("TasksFactory.getInstance() - taskId={}, taskType={}", taskId, taskType);

        return switch (taskType.toUpperCase()) {
            case "TASK_TYPE_001" -> {
                try {
                    Tsk001 args = objectMapper.readValue(taskArgsJson, Tsk001.class);
                    yield new TaskToRun001(taskId, args);
                } catch (Exception e) {
                    throw new IllegalArgumentException(
                            "Failed to deserialize task args for TASK_TYPE_001: " + e.getMessage(), e);
                }
            }
            case "TASK_TYPE_002" -> {
                try {
                    Tsk002 args = objectMapper.readValue(taskArgsJson, Tsk002.class);
                    yield new TaskToRun002(taskId, args);
                } catch (Exception e) {
                    throw new IllegalArgumentException(
                            "Failed to deserialize task args for TASK_TYPE_002: " + e.getMessage(), e);
                }
            }
            default -> throw new IllegalArgumentException("Unknown task type: " + taskType);
        };
    }
}
