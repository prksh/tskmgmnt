package com.taskmanager.service;

import com.taskmanager.dto.CreateTaskRequest;
import com.taskmanager.dto.TaskSearchRequest;
import com.taskmanager.dto.UpdateTaskRequest;
import com.taskmanager.entity.Task;
import com.taskmanager.entity.TaskStatus;
import com.taskmanager.entity.TaskType;
import com.taskmanager.repository.TaskRepository;
import com.taskmanager.repository.TaskTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class TaskServiceTest {

    @Autowired
    private TaskService taskService;

    @Autowired
    private TaskTypeRepository taskTypeRepository;

    @Autowired
    private TaskRepository taskRepository;

    // -------------------------------------------------------------------------
    // Setup
    // -------------------------------------------------------------------------

    @BeforeEach
    void setUp() {
        taskRepository.deleteAll();

        // TaskType no longer has isRecurring or cronExpression — build with only
        // the fields that still exist: taskTypeName and inputTemplate.
        if (!taskTypeRepository.existsByTaskTypeName("TASK_TYPE_001")) {
            taskTypeRepository.save(TaskType.builder()
                    .taskTypeName("TASK_TYPE_001")
                    .inputTemplate("{\"param1\": \"\", \"param2\": \"\", \"retryCount\": 0}")
                    .build());
        }

        if (!taskTypeRepository.existsByTaskTypeName("TASK_TYPE_002")) {
            taskTypeRepository.save(TaskType.builder()
                    .taskTypeName("TASK_TYPE_002")
                    .inputTemplate("{\"sourceUrl\": \"\", \"targetPath\": \"\", \"timeout\": 30}")
                    .build());
        }
    }

    // -------------------------------------------------------------------------
    // createTask — happy paths
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("createTask: one-shot task with dueDate derives cron automatically")
    void createTask_oneshotWithDueDate_derivesCronAndPersists() {
        LocalDateTime due = LocalDateTime.now().plusDays(1);

        CreateTaskRequest req = new CreateTaskRequest();
        req.setTitle("One-shot Task");
        req.setDescription("Runs once at due date");
        req.setTaskType("TASK_TYPE_001");
        req.setTaskArgs("{\"param1\": \"hello\", \"param2\": \"world\", \"retryCount\": 1}");
        req.setDueDate(due);
        req.setIsRecurring(false);
        // No cronExpression supplied — service should derive one from dueDate

        Task task = taskService.createTask(req);

        assertThat(task.getId()).isNotNull();
        assertThat(task.getTitle()).isEqualTo("One-shot Task");
        assertThat(task.getIsRecurring()).isFalse();
        assertThat(task.getStatus()).isEqualTo(TaskStatus.SCHEDULED);
        // Cron must be derived: "0 {minute} {hour} {day} {month} ?"
        String expectedCron = TaskService.toOneshotCron(due);
        assertThat(task.getCronExpression()).isEqualTo(expectedCron);
    }

    @Test
    @DisplayName("createTask: one-shot task with explicit cron uses the supplied cron as-is")
    void createTask_oneshotWithExplicitCron_usesSuppliedCron() {
        String explicitCron = "0 45 10 15 6 ?"; // one-shot: 15 Jun at 10:45

        CreateTaskRequest req = new CreateTaskRequest();
        req.setTitle("Explicit Cron Task");
        req.setTaskType("TASK_TYPE_001");
        req.setTaskArgs("{\"param1\": \"x\", \"param2\": \"y\", \"retryCount\": 0}");
        req.setIsRecurring(false);
        req.setCronExpression(explicitCron);
        // dueDate omitted — cron alone is sufficient for one-shot

        Task task = taskService.createTask(req);

        assertThat(task.getCronExpression()).isEqualTo(explicitCron);
        assertThat(task.getIsRecurring()).isFalse();
    }

    @Test
    @DisplayName("createTask: recurring task stores the supplied cron unchanged")
    void createTask_recurring_storesSuppliedCron() {
        String recurringCron = "0 0 9 * * MON-FRI";

        CreateTaskRequest req = new CreateTaskRequest();
        req.setTitle("Daily Recurring Task");
        req.setTaskType("TASK_TYPE_002");
        req.setTaskArgs("{\"sourceUrl\": \"http://example.com\", \"targetPath\": \"/tmp\", \"timeout\": 10}");
        req.setIsRecurring(true);
        req.setCronExpression(recurringCron);

        Task task = taskService.createTask(req);

        assertThat(task.getIsRecurring()).isTrue();
        assertThat(task.getCronExpression()).isEqualTo(recurringCron);
        assertThat(task.getStatus()).isEqualTo(TaskStatus.SCHEDULED);
    }

    // -------------------------------------------------------------------------
    // createTask — validation failures
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("createTask: unknown task type throws IllegalArgumentException")
    void createTask_unknownType_throws() {
        CreateTaskRequest req = new CreateTaskRequest();
        req.setTitle("Bad Task");
        req.setTaskType("UNKNOWN_TYPE");
        req.setTaskArgs("{}");
        req.setDueDate(LocalDateTime.now().plusDays(1));

        assertThatThrownBy(() -> taskService.createTask(req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown task type");
    }

    @Test
    @DisplayName("createTask: recurring task without cron expression throws")
    void createTask_recurringWithoutCron_throws() {
        CreateTaskRequest req = new CreateTaskRequest();
        req.setTitle("Bad Recurring");
        req.setTaskType("TASK_TYPE_001");
        req.setTaskArgs("{\"param1\": \"a\", \"param2\": \"b\", \"retryCount\": 0}");
        req.setIsRecurring(true);
        // No cronExpression provided

        assertThatThrownBy(() -> taskService.createTask(req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cron expression is required");
    }

    @Test
    @DisplayName("createTask: one-shot task with neither dueDate nor cron throws")
    void createTask_oneshotWithNoDateOrCron_throws() {
        CreateTaskRequest req = new CreateTaskRequest();
        req.setTitle("No Schedule Task");
        req.setTaskType("TASK_TYPE_001");
        req.setTaskArgs("{\"param1\": \"a\", \"param2\": \"b\", \"retryCount\": 0}");
        req.setIsRecurring(false);
        // Neither dueDate nor cronExpression

        assertThatThrownBy(() -> taskService.createTask(req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("dueDate or a cronExpression must be provided");
    }

    // -------------------------------------------------------------------------
    // getTaskById
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("getTaskById: returns the correct task")
    void getTaskById_returnsTask() {
        Task saved = taskService.createTask(buildOneshotRequest("Fetch Me", LocalDateTime.now().plusDays(3)));

        Task found = taskService.getTaskById(saved.getId());

        assertThat(found.getId()).isEqualTo(saved.getId());
        assertThat(found.getTitle()).isEqualTo("Fetch Me");
    }

    @Test
    @DisplayName("getTaskById: non-existent ID throws EntityNotFoundException")
    void getTaskById_notFound_throws() {
        assertThatThrownBy(() -> taskService.getTaskById(999999))
                .hasMessageContaining("Task not found");
    }

    // -------------------------------------------------------------------------
    // updateTaskSchedule
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("updateTaskSchedule: title and description update is persisted")
    void updateTask_titleAndDescription_updated() {
        Task original = taskService.createTask(buildOneshotRequest("Original Title", LocalDateTime.now().plusDays(5)));

        UpdateTaskRequest update = new UpdateTaskRequest();
        update.setTitle("Updated Title");
        update.setDescription("Updated description");

        Task updated = taskService.updateTaskSchedule(original.getId(), update);

        assertThat(updated.getTitle()).isEqualTo("Updated Title");
        assertThat(updated.getDescription()).isEqualTo("Updated description");
    }

    @Test
    @DisplayName("updateTaskSchedule: changing to recurring with new cron updates cron expression")
    void updateTask_switchToRecurring_updatesCron() {
        Task original = taskService.createTask(buildOneshotRequest("Was One-shot", LocalDateTime.now().plusDays(5)));

        UpdateTaskRequest update = new UpdateTaskRequest();
        update.setIsRecurring(true);
        update.setCronExpression("0 0 8 * * *");

        Task updated = taskService.updateTaskSchedule(original.getId(), update);

        assertThat(updated.getIsRecurring()).isTrue();
        assertThat(updated.getCronExpression()).isEqualTo("0 0 8 * * *");
        assertThat(updated.getStatus()).isEqualTo(TaskStatus.SCHEDULED);
    }

    @Test
    @DisplayName("updateTaskSchedule: updating dueDate rederives the one-shot cron")
    void updateTask_newDueDate_rederivesCron() {
        Task original = taskService.createTask(buildOneshotRequest("Rescheduled", LocalDateTime.now().plusDays(2)));

        LocalDateTime newDue = LocalDateTime.now().plusDays(10);
        UpdateTaskRequest update = new UpdateTaskRequest();
        update.setDueDate(newDue);
        update.setIsRecurring(false);

        Task updated = taskService.updateTaskSchedule(original.getId(), update);

        assertThat(updated.getCronExpression()).isEqualTo(TaskService.toOneshotCron(newDue));
    }

    // -------------------------------------------------------------------------
    // searchTasks
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("searchTasks: filter by partial title returns matching tasks")
    void searchTasks_byTitle_returnsMatches() {
        taskService.createTask(buildOneshotRequest("Report Generation", LocalDateTime.now().plusDays(1)));
        taskService.createTask(buildOneshotRequest("Data Cleanup", LocalDateTime.now().plusDays(2)));

        TaskSearchRequest search = new TaskSearchRequest();
        search.setTitle("Report");

        List<Task> results = taskService.searchTasks(search);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getTitle()).containsIgnoringCase("Report");
    }

    @Test
    @DisplayName("searchTasks: filter by isCompleted=false returns only incomplete tasks")
    void searchTasks_byCompletion_returnsIncomplete() {
        taskService.createTask(buildOneshotRequest("Pending Task", LocalDateTime.now().plusDays(1)));

        TaskSearchRequest search = new TaskSearchRequest();
        search.setIsCompleted(false);

        List<Task> results = taskService.searchTasks(search);

        assertThat(results).isNotEmpty();
        assertThat(results).allMatch(t -> Boolean.FALSE.equals(t.getIsCompleted()));
    }

    @Test
    @DisplayName("searchTasks: filter by due date range returns tasks within range")
    void searchTasks_byDueDateRange_returnsTasksInRange() {
        LocalDateTime base = LocalDateTime.now();
        taskService.createTask(buildOneshotRequest("Near Task", base.plusDays(2)));
        taskService.createTask(buildOneshotRequest("Far Task", base.plusDays(30)));

        TaskSearchRequest search = new TaskSearchRequest();
        search.setDueDateFrom(base.plusDays(1));
        search.setDueDateTo(base.plusDays(5));

        List<Task> results = taskService.searchTasks(search);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getTitle()).isEqualTo("Near Task");
    }

    @Test
    @DisplayName("searchTasks: no criteria returns all tasks")
    void searchTasks_noCriteria_returnsAll() {
        taskService.createTask(buildOneshotRequest("Task A", LocalDateTime.now().plusDays(1)));
        taskService.createTask(buildOneshotRequest("Task B", LocalDateTime.now().plusDays(2)));

        List<Task> results = taskService.searchTasks(new TaskSearchRequest());

        assertThat(results).hasSizeGreaterThanOrEqualTo(2);
    }

    // -------------------------------------------------------------------------
    // toOneshotCron utility
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("toOneshotCron: produces correct Spring cron from LocalDateTime")
    void toOneshotCron_producesCorrectFormat() {
        LocalDateTime dt = LocalDateTime.of(2025, 12, 25, 14, 30, 0);
        String cron = TaskService.toOneshotCron(dt);
        // Expected: "0 {minute} {hour} {day} {month} ?"
        assertThat(cron).isEqualTo("0 30 14 25 12 ?");
    }

    @Test
    @DisplayName("toOneshotCron: midnight produces correct cron")
    void toOneshotCron_midnight_correct() {
        LocalDateTime dt = LocalDateTime.of(2026, 1, 1, 0, 0, 0);
        assertThat(TaskService.toOneshotCron(dt)).isEqualTo("0 0 0 1 1 ?");
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private CreateTaskRequest buildOneshotRequest(String title, LocalDateTime dueDate) {
        CreateTaskRequest req = new CreateTaskRequest();
        req.setTitle(title);
        req.setTaskType("TASK_TYPE_001");
        req.setTaskArgs("{\"param1\": \"a\", \"param2\": \"b\", \"retryCount\": 0}");
        req.setDueDate(dueDate);
        req.setIsRecurring(false);
        return req;
    }
}
