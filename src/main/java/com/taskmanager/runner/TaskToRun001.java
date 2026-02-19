package com.taskmanager.runner;

import com.taskmanager.pojo.Tsk001;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Task runner for TASK_TYPE_001. Receives a Tsk001 POJO deserialized from taskArgs JSON.
 */
public class TaskToRun001 implements Runnable {

    private static final Logger log = LoggerFactory.getLogger(TaskToRun001.class);

    private final int taskId;
    private final Tsk001 taskArgs;

    public TaskToRun001(int taskId, Tsk001 taskArgs) {
        this.taskId = taskId;
        this.taskArgs = taskArgs;
    }

    @Override
    public void run() {
        log.info("[TaskToRun001] Starting - taskId={}, param1={}, param2={}, retryCount={}",
                taskId, taskArgs.getParam1(), taskArgs.getParam2(), taskArgs.getRetryCount());
        try {
            // TODO: replace with real business logic
            Thread.sleep(500);
            log.info("[TaskToRun001] Completed - taskId={}", taskId);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("[TaskToRun001] Interrupted - taskId={}", taskId, e);
        }
    }
}
