package com.taskmanager.service;

import com.taskmanager.dto.CreateTaskRequest;
import com.taskmanager.dto.TaskSearchRequest;
import com.taskmanager.dto.UpdateTaskRequest;
import com.taskmanager.entity.Task;
import com.taskmanager.entity.TaskStatus;
import com.taskmanager.repository.TaskRepository;
import com.taskmanager.repository.TaskTypeRepository;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

@Service
public class TaskService {

    private static final Logger log = LoggerFactory.getLogger(TaskService.class);

    private final TaskRepository taskRepository;
    private final TaskTypeRepository taskTypeRepository;
    private final ThreadPoolTaskScheduler taskScheduler;
    private final TaskExecutor taskExecutor;

    /** Tracks active ScheduledFutures by task ID so they can be cancelled on update. */
    private final Map<Integer, ScheduledFuture<?>> scheduledFutures = new ConcurrentHashMap<>();

    public TaskService(TaskRepository taskRepository,
                       TaskTypeRepository taskTypeRepository,
                       ThreadPoolTaskScheduler taskScheduler,
                       TaskExecutor taskExecutor) {
        this.taskRepository = taskRepository;
        this.taskTypeRepository = taskTypeRepository;
        this.taskScheduler = taskScheduler;
        this.taskExecutor = taskExecutor;
    }

    // -------------------------------------------------------------------------
    // createTask
    // -------------------------------------------------------------------------

    @Transactional
    public Task createTask(CreateTaskRequest request) {
        // Validate task type exists
        taskTypeRepository.findByTaskTypeName(request.getTaskType())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unknown task type: " + request.getTaskType()));

        Boolean isRecurring = Boolean.TRUE.equals(request.getIsRecurring());

        String cronExpr = resolveCronExpression(isRecurring, request.getCronExpression(), request.getDueDate());

        Task task = Task.builder()
                .title(request.getTitle())
                .description(request.getDescription())
                .dueDate(request.getDueDate())
                .taskType(request.getTaskType())
                .taskArgs(request.getTaskArgs())
                .status(TaskStatus.SCHEDULED)
                .isRecurring(isRecurring)
                .cronExpression(cronExpr)
                .build();

        task = taskRepository.save(task);
        log.info("Task created - id={}, type={}, recurring={}, cron={}",
                task.getId(), task.getTaskType(), task.getIsRecurring(), task.getCronExpression());

        scheduleTask(task);
        return task;
    }

    // -------------------------------------------------------------------------
    // updateTaskSchedule
    // -------------------------------------------------------------------------

    @Transactional
    public Task updateTaskSchedule(Integer taskId, UpdateTaskRequest request) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new EntityNotFoundException("Task not found: " + taskId));

        if (request.getTitle() != null)       task.setTitle(request.getTitle());
        if (request.getDescription() != null) task.setDescription(request.getDescription());
        if (request.getDueDate() != null)     task.setDueDate(request.getDueDate());

        // Recalculate isRecurring — use request value if supplied, else keep existing
        Boolean isRecurring = request.getIsRecurring() != null
                ? request.getIsRecurring()
                : task.getIsRecurring();
        task.setIsRecurring(isRecurring);

        // Recalculate cron expression based on updated flags/dates
        LocalDateTime effectiveDueDate = request.getDueDate() != null ? request.getDueDate() : task.getDueDate();
        String cronExpr = resolveCronExpression(isRecurring, request.getCronExpression(), effectiveDueDate);
        task.setCronExpression(cronExpr);
        task.setStatus(TaskStatus.SCHEDULED);

        task = taskRepository.save(task);
        cancelScheduledFuture(taskId);
        scheduleTask(task);

        log.info("Task updated and rescheduled - id={}, cron={}", taskId, cronExpr);
        return task;
    }

    // -------------------------------------------------------------------------
    // searchTasks
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<Task> searchTasks(TaskSearchRequest request) {
        return taskRepository.searchTasks(
                request.getIsCompleted(),
                request.getTitle(),
                request.getDueDateFrom(),
                request.getDueDateTo()
        );
    }

    @Transactional(readOnly = true)
    public List<Task> getAllTasks() {
        return taskRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Task getTaskById(Integer id) {
        return taskRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Task not found: " + id));
    }

    // -------------------------------------------------------------------------
    // Cron resolution
    // -------------------------------------------------------------------------

    /**
     * Determines the cron expression to store and schedule with.
     *
     * isRecurring = true  → use the caller-supplied recurring cron expression as-is.
     * isRecurring = false → derive a one-shot cron from dueDate
     *                       (e.g. 2025-12-25T14:30 → "0 30 14 25 12 ?"),
     *                       unless the caller explicitly supplied a one-shot cron.
     */
    private String resolveCronExpression(Boolean isRecurring, String suppliedCron, LocalDateTime dueDate) {
        if (Boolean.TRUE.equals(isRecurring)) {
            if (suppliedCron == null || suppliedCron.isBlank()) {
                throw new IllegalArgumentException(
                        "A cron expression is required when isRecurring is true.");
            }
            return suppliedCron;
        }

        // One-shot: prefer an explicitly supplied cron, otherwise derive from dueDate
        if (suppliedCron != null && !suppliedCron.isBlank()) {
            return suppliedCron;
        }
        if (dueDate == null) {
            throw new IllegalArgumentException(
                    "Either a dueDate or a cronExpression must be provided for one-shot tasks.");
        }
        return toOneshotCron(dueDate);
    }

    /**
     * Converts a LocalDateTime to a Spring-compatible one-shot cron expression.
     * Format: "0 {minute} {hour} {day} {month} ?"
     * The '?' in the day-of-week position tells the scheduler to ignore that field,
     * so the trigger fires exactly once at the specified date and time.
     */
    static String toOneshotCron(LocalDateTime dt) {
        return String.format("0 %d %d %d %d ?",
                dt.getMinute(),
                dt.getHour(),
                dt.getDayOfMonth(),
                dt.getMonthValue());
    }

    // -------------------------------------------------------------------------
    // Scheduling helpers
    // -------------------------------------------------------------------------

    private void scheduleTask(Task task) {
        if (task.getTaskArgs() == null || task.getTaskArgs().isBlank()) {
            log.warn("Task id={} has no task args — skipping scheduling", task.getId());
            return;
        }
        if (task.getCronExpression() == null || task.getCronExpression().isBlank()) {
            log.warn("Task id={} has no cron expression — skipping scheduling", task.getId());
            return;
        }

        Runnable runnable = buildTrackedRunnable(task);
        CronTrigger trigger = new CronTrigger(task.getCronExpression());
        ScheduledFuture<?> future = taskScheduler.schedule(runnable, trigger);
        scheduledFutures.put(task.getId(), future);

        log.info("Task id={} scheduled (recurring={}) with cron '{}'",
                task.getId(), task.getIsRecurring(), task.getCronExpression());
    }

    /**
     * Wraps the inner Runnable with DB status tracking.
     * For one-shot tasks, cancels its own ScheduledFuture after the first run.
     */
    private Runnable buildTrackedRunnable(Task task) {
        int taskId = task.getId();
        String taskType = task.getTaskType();
        String taskArgs = task.getTaskArgs();
        boolean recurring = Boolean.TRUE.equals(task.getIsRecurring());

        return () -> {
            updateTaskStatus(taskId, TaskStatus.RUNNING, null);
            try {
                taskExecutor.execute(taskId, taskType, taskArgs).run();
                updateTaskStatus(taskId, TaskStatus.COMPLETED, "SUCCESS");
                if (!recurring) {
                    markCompleted(taskId);
                    cancelScheduledFuture(taskId); // self-cancel after one-shot fires
                }
            } catch (Exception e) {
                log.error("Task id={} failed: {}", taskId, e.getMessage(), e);
                updateTaskStatus(taskId, TaskStatus.FAILED, "ERROR: " + e.getMessage());
            }
        };
    }

    @Transactional
    protected void updateTaskStatus(int taskId, TaskStatus status, String result) {
        taskRepository.findById(taskId).ifPresent(t -> {
            t.setStatus(status);
            t.setLastRunTime(LocalDateTime.now());
            if (result != null) t.setLastRunTimeResult(result);
            taskRepository.save(t);
        });
    }

    @Transactional
    protected void markCompleted(int taskId) {
        taskRepository.findById(taskId).ifPresent(t -> {
            t.setIsCompleted(true);
            taskRepository.save(t);
        });
    }

    private void cancelScheduledFuture(Integer taskId) {
        ScheduledFuture<?> existing = scheduledFutures.remove(taskId);
        if (existing != null) {
            existing.cancel(false);
            log.info("Cancelled schedule for task id={}", taskId);
        }
    }
}
