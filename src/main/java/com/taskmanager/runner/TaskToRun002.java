package com.taskmanager.runner;

import com.taskmanager.pojo.Tsk002;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Task runner for TASK_TYPE_002. Receives a Tsk002 POJO deserialized from taskArgs JSON.
 */
public class TaskToRun002 implements Runnable {

    private static final Logger log = LoggerFactory.getLogger(TaskToRun002.class);

    private final int taskId;
    private final Tsk002 taskArgs;

    public TaskToRun002(int taskId, Tsk002 taskArgs) {
        this.taskId = taskId;
        this.taskArgs = taskArgs;
    }

    @Override
    public void run() {
        log.info("[TaskToRun002] Starting - taskId={}, sourceUrl={}, targetPath={}, timeout={}",
                taskId, taskArgs.getSourceUrl(), taskArgs.getTargetPath(), taskArgs.getTimeout());
        try {
            // TODO: replace with real business logic
            Thread.sleep(300);
            log.info("[TaskToRun002] Completed - taskId={}", taskId);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("[TaskToRun002] Interrupted - taskId={}", taskId, e);
        }
    }
}
