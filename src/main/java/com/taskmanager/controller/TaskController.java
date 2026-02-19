package com.taskmanager.controller;

import com.taskmanager.dto.CreateTaskRequest;
import com.taskmanager.dto.TaskSearchRequest;
import com.taskmanager.dto.UpdateTaskRequest;
import com.taskmanager.entity.Task;
import com.taskmanager.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * REST endpoints for Task lifecycle management.
 *
 * POST   /api/tasks           — create & schedule a task
 * GET    /api/tasks           — list all tasks
 * GET    /api/tasks/{id}      — get task by ID
 * PUT    /api/tasks/{id}      — update task schedule/metadata
 * GET    /api/tasks/search    — search by isCompleted, title, dueDateFrom, dueDateTo
 * POST   /api/tasks/search    — same search via request body
 */
@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @PostMapping
    public ResponseEntity<Task> createTask(@Valid @RequestBody CreateTaskRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(taskService.createTask(request));
    }

    @GetMapping
    public ResponseEntity<List<Task>> getAllTasks() {
        return ResponseEntity.ok(taskService.getAllTasks());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Task> getTaskById(@PathVariable Integer id) {
        return ResponseEntity.ok(taskService.getTaskById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Task> updateTask(@PathVariable Integer id,
                                           @RequestBody UpdateTaskRequest request) {
        return ResponseEntity.ok(taskService.updateTaskSchedule(id, request));
    }

    @GetMapping("/search")
    public ResponseEntity<List<Task>> searchTasks(
            @RequestParam(required = false) Boolean isCompleted,
            @RequestParam(required = false) String title,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dueDateFrom,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dueDateTo) {

        TaskSearchRequest req = new TaskSearchRequest();
        req.setIsCompleted(isCompleted);
        req.setTitle(title);
        req.setDueDateFrom(dueDateFrom);
        req.setDueDateTo(dueDateTo);
        return ResponseEntity.ok(taskService.searchTasks(req));
    }

    @PostMapping("/search")
    public ResponseEntity<List<Task>> searchTasksByBody(@RequestBody TaskSearchRequest request) {
        return ResponseEntity.ok(taskService.searchTasks(request));
    }
}
