package com.taskmanager.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * Core Task entity.
 *
 * cronExpression behaviour:
 *   - isRecurring = false → cron expression represents a one-time execution
 *     at the specific due date/time (e.g. "0 30 14 25 12 ?")
 *   - isRecurring = true  → cron expression represents a recurring schedule
 *     (e.g. "0 0 9 * * MON-FRI")
 *
 * In both cases the same field drives ThreadPoolTaskScheduler via CronTrigger.
 * For one-time tasks the scheduler fires once; subsequent fires are suppressed
 * by the COMPLETED status check in the tracked runnable.
 */
@Entity
@Table(name = "task")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @NotBlank(message = "Title is required")
    @Size(max = 100, message = "Title must not exceed 100 characters")
    @Column(name = "title", nullable = false, length = 100)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "is_completed")
    private Boolean isCompleted = false;

    @Column(name = "due_date")
    private LocalDateTime dueDate;

    @Column(name = "task_type")
    private String taskType;

    @Column(name = "task_args", columnDefinition = "TEXT")
    private String taskArgs;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private TaskStatus status = TaskStatus.SCHEDULED;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "modified_at")
    private LocalDateTime modifiedAt;

    @Column(name = "last_run_time")
    private LocalDateTime lastRunTime;

    @Column(name = "last_run_time_result", columnDefinition = "TEXT")
    private String lastRunTimeResult;

    @Column(name = "is_recurring")
    private Boolean isRecurring = false;

    /**
     * When isRecurring = false: a one-shot cron expression derived from dueDate,
     *   e.g. dueDate 2025-12-25T14:30:00 → "0 30 14 25 12 ?"
     * When isRecurring = true: a standard recurring cron expression supplied by
     *   the caller, e.g. "0 0 9 * * MON-FRI"
     */
    @Column(name = "cron_expression")
    private String cronExpression;

    public Task() {}

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        modifiedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        modifiedAt = LocalDateTime.now();
    }

    // ---- Getters ----
    public Integer getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Boolean getIsCompleted() { return isCompleted; }
    public LocalDateTime getDueDate() { return dueDate; }
    public String getTaskType() { return taskType; }
    public String getTaskArgs() { return taskArgs; }
    public TaskStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getModifiedAt() { return modifiedAt; }
    public LocalDateTime getLastRunTime() { return lastRunTime; }
    public String getLastRunTimeResult() { return lastRunTimeResult; }
    public Boolean getIsRecurring() { return isRecurring; }
    public String getCronExpression() { return cronExpression; }

    // ---- Setters ----
    public void setId(Integer id) { this.id = id; }
    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
    public void setIsCompleted(Boolean isCompleted) { this.isCompleted = isCompleted; }
    public void setDueDate(LocalDateTime dueDate) { this.dueDate = dueDate; }
    public void setTaskType(String taskType) { this.taskType = taskType; }
    public void setTaskArgs(String taskArgs) { this.taskArgs = taskArgs; }
    public void setStatus(TaskStatus status) { this.status = status; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public void setModifiedAt(LocalDateTime modifiedAt) { this.modifiedAt = modifiedAt; }
    public void setLastRunTime(LocalDateTime lastRunTime) { this.lastRunTime = lastRunTime; }
    public void setLastRunTimeResult(String lastRunTimeResult) { this.lastRunTimeResult = lastRunTimeResult; }
    public void setIsRecurring(Boolean isRecurring) { this.isRecurring = isRecurring; }
    public void setCronExpression(String cronExpression) { this.cronExpression = cronExpression; }

    // ---- Builder ----
    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private String title;
        private String description;
        private Boolean isCompleted = false;
        private LocalDateTime dueDate;
        private String taskType;
        private String taskArgs;
        private TaskStatus status = TaskStatus.SCHEDULED;
        private Boolean isRecurring = false;
        private String cronExpression;

        public Builder title(String v)          { this.title = v; return this; }
        public Builder description(String v)    { this.description = v; return this; }
        public Builder isCompleted(Boolean v)   { this.isCompleted = v; return this; }
        public Builder dueDate(LocalDateTime v) { this.dueDate = v; return this; }
        public Builder taskType(String v)       { this.taskType = v; return this; }
        public Builder taskArgs(String v)       { this.taskArgs = v; return this; }
        public Builder status(TaskStatus v)     { this.status = v; return this; }
        public Builder isRecurring(Boolean v)   { this.isRecurring = v; return this; }
        public Builder cronExpression(String v) { this.cronExpression = v; return this; }

        public Task build() {
            Task t = new Task();
            t.title = this.title;
            t.description = this.description;
            t.isCompleted = this.isCompleted;
            t.dueDate = this.dueDate;
            t.taskType = this.taskType;
            t.taskArgs = this.taskArgs;
            t.status = this.status;
            t.isRecurring = this.isRecurring;
            t.cronExpression = this.cronExpression;
            return t;
        }
    }

    @Override
    public String toString() {
        return "Task{id=" + id + ", title='" + title + "', status=" + status + ", isRecurring=" + isRecurring + "}";
    }
}
