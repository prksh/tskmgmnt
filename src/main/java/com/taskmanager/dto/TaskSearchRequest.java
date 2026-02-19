package com.taskmanager.dto;

import java.time.LocalDateTime;

public class TaskSearchRequest {

    private Boolean isCompleted;
    private String title;
    private LocalDateTime dueDateFrom;
    private LocalDateTime dueDateTo;

    public Boolean getIsCompleted() { return isCompleted; }
    public void setIsCompleted(Boolean isCompleted) { this.isCompleted = isCompleted; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public LocalDateTime getDueDateFrom() { return dueDateFrom; }
    public void setDueDateFrom(LocalDateTime dueDateFrom) { this.dueDateFrom = dueDateFrom; }
    public LocalDateTime getDueDateTo() { return dueDateTo; }
    public void setDueDateTo(LocalDateTime dueDateTo) { this.dueDateTo = dueDateTo; }
}
