package com.taskmanager.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;

/**
 * Represents a registered task type with its JSON input template.
 * The template defines the argument structure (field names matching the
 * target POJO) that the UI must fill in when creating a Task.
 */
@Entity
@Table(name = "task_type")
public class TaskType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @NotBlank(message = "TaskTypeName is required")
    @Column(name = "task_type_name", nullable = false, unique = true)
    private String taskTypeName;

    /**
     * JSON document whose keys match the field names of the POJO
     * passed to TaskExecutor.execute(). Serves as the template
     * the UI fills in when creating a task.
     */
    @Column(name = "input_template", columnDefinition = "TEXT")
    private String inputTemplate;

    public TaskType() {}

    public TaskType(Integer id, String taskTypeName, String inputTemplate) {
        this.id = id;
        this.taskTypeName = taskTypeName;
        this.inputTemplate = inputTemplate;
    }

    public Integer getId() { return id; }
    public String getTaskTypeName() { return taskTypeName; }
    public String getInputTemplate() { return inputTemplate; }

    public void setId(Integer id) { this.id = id; }
    public void setTaskTypeName(String taskTypeName) { this.taskTypeName = taskTypeName; }
    public void setInputTemplate(String inputTemplate) { this.inputTemplate = inputTemplate; }

    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private Integer id;
        private String taskTypeName;
        private String inputTemplate;

        public Builder id(Integer id) { this.id = id; return this; }
        public Builder taskTypeName(String v) { this.taskTypeName = v; return this; }
        public Builder inputTemplate(String v) { this.inputTemplate = v; return this; }

        public TaskType build() {
            return new TaskType(id, taskTypeName, inputTemplate);
        }
    }

    @Override
    public String toString() {
        return "TaskType{id=" + id + ", taskTypeName='" + taskTypeName + "'}";
    }
}
