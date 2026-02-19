package com.taskmanager.controller;

import com.taskmanager.entity.TaskType;
import com.taskmanager.service.TaskTypeService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/task-types")
public class TaskTypeController {

    private final TaskTypeService taskTypeService;

    public TaskTypeController(TaskTypeService taskTypeService) {
        this.taskTypeService = taskTypeService;
    }

    @GetMapping
    public ResponseEntity<List<TaskType>> listTaskTypes() {
        return ResponseEntity.ok(taskTypeService.getAllTaskTypes());
    }

    @PostMapping
    public ResponseEntity<TaskType> createTaskType(@RequestBody TaskType taskType) {
        return ResponseEntity.status(HttpStatus.CREATED).body(taskTypeService.createTaskType(taskType));
    }
}
