# Task Management Service

A RESTful task management service built with Spring Boot 3.4.2, Spring Data JPA, and an H2 in-memory database. The service allows clients to define typed tasks, schedule them for one-time or recurring execution, and track their lifecycle from creation through completion or failure. Task execution is driven by a `ThreadPoolTaskScheduler` backed by Java 21 virtual threads, with scheduling expressed entirely in CRON notation.

---

## Table of Contents

- [Architecture Overview](#architecture-overview)
- [Data Model](#data-model)
- [Project Structure](#project-structure)
- [Technology Stack](#technology-stack)
- [Getting Started](#getting-started)
- [REST API Reference](#rest-api-reference)
- [Scheduling Behaviour](#scheduling-behaviour)
- [Task Execution Pipeline](#task-execution-pipeline)
- [Adding New Task Types](#adding-new-task-types)
- [Configuration Reference](#configuration-reference)
- [Scalability Considerations](#scalability-considerations)

---

## Architecture Overview

```
┌─────────────────────────────────────────────────────────────────┐
│                        REST Clients                             │
└───────────────────────────┬─────────────────────────────────────┘
                            │ HTTP
┌───────────────────────────▼─────────────────────────────────────┐
│                     Controllers                                 │
│              TaskController  │  TaskTypeController              │
└───────────────────────────┬─────────────────────────────────────┘
                            │
┌───────────────────────────▼─────────────────────────────────────┐
│                      Service Layer                              │
│   TaskService           TaskTypeService        TaskExecutor     │
│   - createTask()        - getAllTaskTypes()     - execute()      │
│   - updateTaskSchedule()- createTaskType()                      │
│   - searchTasks()                                               │
└──────────┬────────────────────────────────┬─────────────────────┘
           │                                │
┌──────────▼───────────┐      ┌─────────────▼───────────────────┐
│   Spring Data JPA    │      │         TasksFactory            │
│   TaskRepository     │      │   getInstance(type, json)       │
│   TaskTypeRepository │      │   Jackson ObjectMapper          │
└──────────┬───────────┘      └──────────┬──────────────────────┘
           │                             │
┌──────────▼───────────┐      ┌──────────▼──────────────────────┐
│     H2 Database      │      │    Task Runners (Runnable)      │
│  task / task_type    │      │  TaskToRun001  │  TaskToRun002   │
└──────────────────────┘      │  (Tsk001 POJO) │ (Tsk002 POJO)  │
                              └──────────┬──────────────────────┘
                                         │
                              ┌──────────▼──────────────────────┐
                              │  ThreadPoolTaskScheduler        │
                              │  (Java 21 Virtual Threads)      │
                              └─────────────────────────────────┘
```

The service separates task *definition* (`TaskType`) from task *instances* (`Task`). A `TaskType` defines what a task does and what arguments it accepts via a JSON template. A `Task` is a scheduled instance of a type, holding the actual argument values and runtime state. At scheduling time, `TaskService` derives or validates a CRON expression, registers a `CronTrigger` with `ThreadPoolTaskScheduler`, and wraps the `Runnable` in status-tracking logic that keeps the database record current throughout execution.

---

## Data Model

### TaskType

Defines a category of task. Registered once; referenced by many task instances.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | INTEGER | PK, auto-increment | Surrogate key |
| `task_type_name` | VARCHAR | NOT NULL, UNIQUE | Logical name used as the task type identifier (e.g. `TASK_TYPE_001`) |
| `input_template` | TEXT | — | JSON document whose keys correspond exactly to the fields of the Java POJO consumed by the task runner. Acts as the argument schema the UI fills in at task creation time |

### Task

Represents a single scheduled task instance.

| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | INTEGER | PK, auto-increment | Surrogate key |
| `title` | VARCHAR(100) | NOT NULL | Human-readable label |
| `description` | TEXT | — | Optional longer description |
| `is_completed` | BOOLEAN | default `false` | Set to `true` by the service after a one-shot task succeeds |
| `due_date` | TIMESTAMP | — | Target execution time for one-shot tasks |
| `task_type` | VARCHAR | — | Matches `task_type_name` in `TaskType` |
| `task_args` | TEXT (JSON) | — | JSON with actual argument values, keyed identically to `TaskType.input_template` |
| `status` | VARCHAR | — | `SCHEDULED`, `RUNNING`, `COMPLETED`, `FAILED`, `DISABLED` |
| `created_at` | TIMESTAMP | immutable | Set on insert via `@PrePersist` |
| `modified_at` | TIMESTAMP | — | Updated on every save via `@PreUpdate` |
| `last_run_time` | TIMESTAMP | — | Timestamp of the most recent execution attempt |
| `last_run_time_result` | TEXT | — | `"SUCCESS"` or `"ERROR: <message>"` from the most recent run |
| `is_recurring` | BOOLEAN | default `false` | Whether the task repeats on a schedule |
| `cron_expression` | VARCHAR | — | CRON expression controlling when the task fires (see [Scheduling Behaviour](#scheduling-behaviour)) |

### TaskStatus Enum

```
SCHEDULED  →  RUNNING  →  COMPLETED
                       ↘  FAILED
           DISABLED
```

---

## Project Structure

```
task-management/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/taskmanager/
    │   │   ├── TaskManagementApplication.java      # Spring Boot entry point
    │   │   ├── config/
    │   │   │   ├── JacksonConfig.java              # ObjectMapper with JavaTimeModule
    │   │   │   ├── SchedulerConfig.java            # ThreadPoolTaskScheduler (virtual threads)
    │   │   │   └── GlobalExceptionHandler.java     # RFC 9457 ProblemDetail error responses
    │   │   ├── controller/
    │   │   │   ├── TaskController.java             # /api/tasks endpoints
    │   │   │   └── TaskTypeController.java         # /api/task-types endpoints
    │   │   ├── dto/
    │   │   │   ├── CreateTaskRequest.java
    │   │   │   ├── UpdateTaskRequest.java
    │   │   │   └── TaskSearchRequest.java
    │   │   ├── entity/
    │   │   │   ├── Task.java
    │   │   │   ├── TaskType.java
    │   │   │   └── TaskStatus.java
    │   │   ├── factory/
    │   │   │   └── TasksFactory.java               # Maps type+JSON → Runnable
    │   │   ├── pojo/
    │   │   │   ├── Tsk001.java                     # Args POJO for TASK_TYPE_001
    │   │   │   └── Tsk002.java                     # Args POJO for TASK_TYPE_002
    │   │   ├── repository/
    │   │   │   ├── TaskRepository.java
    │   │   │   └── TaskTypeRepository.java
    │   │   ├── runner/
    │   │   │   ├── TaskToRun001.java               # Runnable for TASK_TYPE_001
    │   │   │   └── TaskToRun002.java               # Runnable for TASK_TYPE_002
    │   │   └── service/
    │   │       ├── TaskExecutor.java               # Delegates to TasksFactory
    │   │       ├── TaskService.java                # Core business logic + scheduling
    │   │       └── TaskTypeService.java
    │   └── resources/
    │       ├── application.properties
    │       └── data.sql                            # Seed data for TaskType table
    └── test/
        └── java/com/taskmanager/service/
            └── TaskServiceTest.java
```

---

## Technology Stack

| Concern | Choice | Version |
|---|---|---|
| Framework | Spring Boot | 3.4.2 |
| Java | OpenJDK (Virtual Threads) | 21 |
| Persistence | Spring Data JPA / Hibernate | via Boot BOM |
| Database | H2 (in-memory) | current |
| JSON | Jackson + `jackson-datatype-jsr310` | via Boot BOM |
| Scheduling | `ThreadPoolTaskScheduler` + `CronTrigger` | Spring Framework 6 |
| Validation | Jakarta Bean Validation | via Boot BOM |
| Testing | JUnit 5 + AssertJ + Spring Boot Test | via Boot BOM |

---

## Getting Started

### Prerequisites

- Java 21+
- Maven 3.8+

### Build and Run

```bash
# Clone / unzip the project
cd task-management

# Build
mvn clean package

# Run
mvn spring-boot:run
```

The application starts on **port 8080** by default.

### H2 Console

The H2 web console is available at `http://localhost:8080/h2-console`.

| Setting | Value |
|---|---|
| JDBC URL | `jdbc:h2:mem:taskdb` |
| Username | `sa` |
| Password | *(empty)* |

### Seed Data

On startup `data.sql` seeds two task types automatically:

| `task_type_name` | `input_template` |
|---|---|
| `TASK_TYPE_001` | `{"param1": "", "param2": "", "retryCount": 0}` |
| `TASK_TYPE_002` | `{"sourceUrl": "", "targetPath": "", "timeout": 30}` |

---

## REST API Reference

### Task Types

#### List all task types
```
GET /api/task-types
```
Returns all registered task type definitions. Use this to discover valid `taskType` values and the JSON template structure before creating a task.

**Response 200**
```json
[
  {
    "id": 1,
    "taskTypeName": "TASK_TYPE_001",
    "inputTemplate": "{\"param1\": \"\", \"param2\": \"\", \"retryCount\": 0}"
  }
]
```

#### Create a task type
```
POST /api/task-types
Content-Type: application/json

{
  "taskTypeName": "TASK_TYPE_003",
  "inputTemplate": "{\"reportName\": \"\", \"outputFormat\": \"PDF\"}"
}
```

---

### Tasks

#### Create a task
```
POST /api/tasks
Content-Type: application/json
```

**One-shot task — let the service derive the CRON from dueDate:**
```json
{
  "title": "Year-end report",
  "description": "Generate the annual summary",
  "taskType": "TASK_TYPE_001",
  "taskArgs": "{\"param1\": \"annual\", \"param2\": \"summary\", \"retryCount\": 2}",
  "dueDate": "2025-12-31T09:00:00",
  "isRecurring": false
}
```

**One-shot task — explicit CRON (no dueDate required):**
```json
{
  "title": "Midnight rollover",
  "taskType": "TASK_TYPE_002",
  "taskArgs": "{\"sourceUrl\": \"http://feed.example.com\", \"targetPath\": \"/data\", \"timeout\": 60}",
  "isRecurring": false,
  "cronExpression": "0 0 0 1 1 ?"
}
```

**Recurring task:**
```json
{
  "title": "Daily sync",
  "taskType": "TASK_TYPE_002",
  "taskArgs": "{\"sourceUrl\": \"http://feed.example.com\", \"targetPath\": \"/data\", \"timeout\": 30}",
  "isRecurring": true,
  "cronExpression": "0 0 9 * * MON-FRI"
}
```

**Validation rules:**
- `title` — required, max 100 characters
- `taskType` — must match an existing `task_type_name`
- `dueDate` — must be in the future
- `isRecurring: true` — `cronExpression` is **required**
- `isRecurring: false` — either `dueDate` **or** `cronExpression` must be supplied

**Response 201** — the created task with all computed fields populated.

---

#### List all tasks
```
GET /api/tasks
```

#### Get task by ID
```
GET /api/tasks/{id}
```

#### Update a task
```
PUT /api/tasks/{id}
Content-Type: application/json

{
  "title": "Updated title",
  "description": "New description",
  "dueDate": "2026-06-01T10:00:00",
  "isRecurring": false
}
```
All fields are optional. Only supplied fields are updated. The task is automatically cancelled from the scheduler and rescheduled with the new parameters.

---

#### Search tasks
```
GET /api/tasks/search?isCompleted=false&title=report&dueDateFrom=2025-01-01T00:00:00&dueDateTo=2025-12-31T23:59:59
```

All query parameters are optional and combined with AND logic.

| Parameter | Type | Description |
|---|---|---|
| `isCompleted` | boolean | Filter by completion flag |
| `title` | string | Case-insensitive partial match |
| `dueDateFrom` | ISO-8601 datetime | Lower bound of due date range |
| `dueDateTo` | ISO-8601 datetime | Upper bound of due date range |

Alternatively, POST a `TaskSearchRequest` body to `/api/tasks/search` for the same behaviour.

---

### Error Responses

All errors follow [RFC 9457 Problem Detail](https://www.rfc-editor.org/rfc/rfc9457) format:

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "A cron expression is required when isRecurring is true.",
  "instance": "/api/tasks"
}
```

---

## Scheduling Behaviour

All scheduling is expressed as CRON and handled by a single `ThreadPoolTaskScheduler`. The behaviour of the `cron_expression` column on `Task` depends on the `is_recurring` flag:

### One-shot tasks (`isRecurring = false`)

If the caller supplies only a `dueDate`, the service automatically converts it into a Spring-compatible CRON expression via `TaskService.toOneshotCron()`:

```
dueDate: 2025-12-25T14:30:00
→ cronExpression: "0 30 14 25 12 ?"
```

The `?` in the day-of-week position tells Spring's `CronTrigger` to ignore that field, so the trigger fires exactly at the specified date and time. After the task runs successfully, the runner self-cancels its `ScheduledFuture` and marks the task `COMPLETED`, preventing any further fires.

### Recurring tasks (`isRecurring = true`)

The caller must supply a standard six-field Spring CRON expression. The task fires on every matching tick and its status resets to `SCHEDULED` between runs. `isCompleted` is never set to `true` for recurring tasks.

### CRON expression quick reference

| Expression | Meaning |
|---|---|
| `0 30 9 * * MON-FRI` | 09:30 every weekday |
| `0 0 0 1 * ?` | Midnight on the 1st of every month |
| `0 0/15 * * * ?` | Every 15 minutes |
| `0 0 8 ? * 2` | 08:00 every Monday |

---

## Task Execution Pipeline

When a task is created or updated, the following sequence runs:

```
TaskService.createTask()
    │
    ├─ Validate TaskType exists in DB
    ├─ Resolve / derive cronExpression
    ├─ Persist Task entity (status = SCHEDULED)
    │
    └─ scheduleTask()
           │
           ├─ Build CronTrigger from cronExpression
           ├─ Wrap Runnable with status-tracking decorator
           │       │
           │       ├─ Set status = RUNNING, record lastRunTime
           │       ├─ TaskExecutor.execute(taskId, taskType, taskArgsJson)
           │       │       │
           │       │       └─ TasksFactory.getInstance(taskId, taskType, json)
           │       │               │
           │       │               ├─ ObjectMapper.readValue(json, Tsk00N.class)
           │       │               └─ new TaskToRun00N(taskId, tsk00N)
           │       │
           │       ├─ TaskToRun00N.run()   ← actual business logic lives here
           │       │
           │       ├─ On success: status = COMPLETED, lastRunTimeResult = "SUCCESS"
           │       │             (one-shot: isCompleted = true, ScheduledFuture cancelled)
           │       └─ On failure: status = FAILED,    lastRunTimeResult = "ERROR: ..."
           │
           └─ Store ScheduledFuture in ConcurrentHashMap (keyed by taskId)
```

Each Runnable executes on a **Java 21 virtual thread**, configured via `SchedulerConfig`'s `TaskDecorator`. Virtual threads are cheap to create and block without consuming OS threads, making the scheduler well-suited to tasks that involve I/O, sleep, or waiting.

---

## Adding New Task Types

To add a new task type, follow these four steps:

**1. Create the args POJO** in `com.taskmanager.pojo`:
```java
// Tsk003.java
@JsonIgnoreProperties(ignoreUnknown = true)
public class Tsk003 {
    private String reportName;
    private String outputFormat;
    // getters and setters ...
}
```

**2. Create the runner** in `com.taskmanager.runner`:
```java
// TaskToRun003.java
public class TaskToRun003 implements Runnable {
    private final int taskId;
    private final Tsk003 taskArgs;

    public TaskToRun003(int taskId, Tsk003 taskArgs) {
        this.taskId = taskId;
        this.taskArgs = taskArgs;
    }

    @Override
    public void run() {
        // business logic here
    }
}
```

**3. Register the type in `TasksFactory`** — add a new `case` to the switch:
```java
case "TASK_TYPE_003" -> {
    Tsk003 args = objectMapper.readValue(taskArgsJson, Tsk003.class);
    yield new TaskToRun003(taskId, args);
}
```

**4. Insert the `TaskType` record** (via the API or `data.sql`):
```json
POST /api/task-types
{
  "taskTypeName": "TASK_TYPE_003",
  "inputTemplate": "{\"reportName\": \"\", \"outputFormat\": \"PDF\"}"
}
```

The field names in `inputTemplate` must exactly match the field names of your POJO, as Jackson uses them as the deserialization keys.

---

## Configuration Reference

All settings live in `src/main/resources/application.properties`.

| Property | Default | Description |
|---|---|---|
| `spring.datasource.url` | `jdbc:h2:mem:taskdb` | H2 in-memory JDBC URL |
| `spring.jpa.hibernate.ddl-auto` | `update` | Schema strategy; use `validate` in production |
| `spring.jpa.defer-datasource-initialization` | `true` | Ensures Hibernate creates tables before `data.sql` runs |
| `spring.h2.console.enabled` | `true` | Enable the H2 browser console |
| `spring.threads.virtual.enabled` | `true` | Enable virtual threads for Spring MVC |
| `task.scheduler.pool-size` | `10` | Number of scheduler threads for cron bookkeeping |
| `logging.level.com.taskmanager` | `DEBUG` | Application log verbosity |

---

## Scalability Considerations

The current implementation uses an H2 in-memory database and a single JVM's `ThreadPoolTaskScheduler`. This is ideal for development and single-instance deployments, but requires architectural changes for production environments running multiple application instances.

### 1. Move from H2 to PostgreSQL

Replace the H2 in-memory database with a persistent PostgreSQL instance. Update `pom.xml` to include the PostgreSQL JDBC driver and replace the datasource configuration:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/taskdb
spring.datasource.driver-class-name=org.postgresql.Driver
spring.datasource.username=taskuser
spring.datasource.password=secret
spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect
spring.jpa.hibernate.ddl-auto=validate
```

With a shared persistent database, all application instances see the same task definitions and task state, forming the foundation for a distributed deployment.

---

### 2. Prevent Duplicate Execution with ShedLock

When multiple instances of the Task Management application connect to the same PostgreSQL database, every instance will independently schedule and run every task — resulting in the same task executing N times simultaneously. [ShedLock](https://github.com/lukas-pikhart/shedlock) solves this by introducing a distributed lock table in the database: before a task fires, the instance attempts to acquire a named lock; only the one that succeeds proceeds with execution.

Add the ShedLock dependency:
```xml
<dependency>
    <groupId>net.javacrumbs.shedlock</groupId>
    <artifactId>shedlock-spring</artifactId>
    <version>5.x.x</version>
</dependency>
<dependency>
    <groupId>net.javacrumbs.shedlock</groupId>
    <artifactId>shedlock-provider-jdbc-template</artifactId>
    <version>5.x.x</version>
</dependency>
```

Create the lock table in PostgreSQL:
```sql
CREATE TABLE shedlock (
    name       VARCHAR(64) PRIMARY KEY,
    lock_until TIMESTAMP   NOT NULL,
    locked_at  TIMESTAMP   NOT NULL,
    locked_by  VARCHAR(255) NOT NULL
);
```

ShedLock ensures that for any given task name, only one instance holds the execution lock at a time, with automatic expiry if the lock holder crashes.

---

### 3. Task Instance Claiming via Database or Redis

Beyond preventing concurrent execution, each running instance of the Task Management application should *claim* the tasks it is responsible for scheduling. This avoids every instance loading all tasks into its local `ThreadPoolTaskScheduler`.

**Database-based claiming** involves adding a `claimed_by` column (holding the instance ID, e.g. a UUID assigned at startup) and a `claimed_at` timestamp to the `task` table:

```sql
ALTER TABLE task ADD COLUMN claimed_by VARCHAR(255);
ALTER TABLE task ADD COLUMN claimed_at TIMESTAMP;
```

On startup, each instance queries for unclaimed `SCHEDULED` tasks and atomically claims a subset using a conditional update:

```sql
UPDATE task
SET claimed_by = :instanceId, claimed_at = NOW()
WHERE status = 'SCHEDULED'
AND claimed_by IS NULL
AND CTID IN (
    SELECT CTID FROM task
    WHERE status = 'SCHEDULED' AND claimed_by IS NULL
    LIMIT :batchSize
    FOR UPDATE SKIP LOCKED
);
```

`FOR UPDATE SKIP LOCKED` (supported by PostgreSQL) is key — it allows concurrent instances to claim disjoint sets of tasks without blocking each other.

**Redis-based claiming** is an alternative where each task ID is stored as a Redis key with a TTL. An instance that sets the key owns the task. If the instance dies, the TTL expiry automatically releases the claim. Redis's `SET NX PX` command provides atomic acquisition.

---

### 4. Distributing Tasks Among Instances at Startup

When a new application instance starts, it should not simply reload all tasks. A distribution mechanism is needed to divide work fairly among the current cluster:

- **Consistent hashing** — each task ID is hashed and assigned to an instance based on its position in the hash ring. When an instance joins or leaves, only the affected portion of tasks is redistributed.
- **Modular partitioning** — simpler approach where each instance claims tasks where `task_id % total_instances == instance_index`. Requires coordination to agree on `total_instances` and `instance_index`, typically done via a service registry (e.g. Consul, ZooKeeper, or a Kubernetes `StatefulSet` ordinal).
- **Work queue** — rather than having instances pull tasks directly, a coordinator pushes task IDs into a distributed queue (e.g. a Redis list or a Kafka topic). Instances consume from the queue and schedule only the tasks they dequeue.

---

### 5. Rebalancing When a New Instance Joins

When a new instance starts up in a running cluster, existing tasks are already claimed by other instances. A rebalancing step is needed:

- The new instance registers itself with the cluster (e.g. writes its instance ID and capacity to a coordination table or service registry).
- Existing instances detect the new member (via a heartbeat or event) and each voluntarily releases a portion of their claimed tasks — setting `claimed_by = NULL` for tasks above their new fair-share quota.
- The new instance then claims the newly released tasks using the claiming mechanism described above.
- Alternatively, a dedicated coordinator (a single elected leader among the instances, chosen via a leader-election library such as `spring-integration` or a ZooKeeper recipe) can proactively rebalance the `claimed_by` assignments without requiring cooperation from individual instances.

---

### 6. Moving Stuck Tasks — Scheduled but Not Started

A task in `SCHEDULED` status that was claimed by an instance but never transitioned to `RUNNING` represents a stuck task — perhaps because the instance was overloaded, crashed after claiming, or the `ThreadPoolTaskScheduler` missed its trigger window.

A watchdog process (running on one elected instance, or as a separate lightweight process) periodically scans for these tasks:

```sql
SELECT * FROM task
WHERE status = 'SCHEDULED'
AND claimed_by IS NOT NULL
AND claimed_at < NOW() - INTERVAL '5 minutes';
```

For each such task, the watchdog verifies whether the `claimed_by` instance is still alive (via a heartbeat table or health endpoint). If the instance is unresponsive, the task is unclaimed and made available for redistribution:

```sql
UPDATE task
SET claimed_by = NULL, claimed_at = NULL, status = 'SCHEDULED'
WHERE id = :taskId;
```

---

### 7. Handling Instance Shutdown — Releasing Claimed Tasks

When an instance shuts down gracefully (e.g. in response to a SIGTERM in a Kubernetes pod), it should release all its claimed tasks before exiting so other instances can pick them up without waiting for a watchdog timeout.

This is implemented as a Spring `DisposableBean` or `@PreDestroy` hook:

```java
@PreDestroy
public void releaseClaimedTasksOnShutdown() {
    log.info("Instance {} shutting down — releasing claimed tasks", instanceId);
    taskRepository.releaseAllClaimedBy(instanceId);
    // Cancel all ScheduledFutures gracefully
    scheduledFutures.values().forEach(f -> f.cancel(false));
    taskScheduler.shutdown();
}
```

For ungraceful shutdowns (process kill, hardware failure), the watchdog mechanism in step 6 handles recovery. A `claimed_at` TTL enforced by the watchdog ensures that orphaned claims are detected and released within a configurable window, bounding the maximum time a task is stuck before another instance reschedules it.

---

### Summary of Distributed Architecture

```
                        ┌─────────────────────────┐
                        │     PostgreSQL DB        │
                        │  task / task_type        │
                        │  shedlock                │
                        │  instance_heartbeat      │
                        └────────────┬────────────┘
                                     │
              ┌──────────────────────┼──────────────────────┐
              │                      │                      │
   ┌──────────▼──────────┐ ┌─────────▼───────────┐ ┌───────▼─────────────┐
   │  App Instance A     │ │  App Instance B      │ │  App Instance C     │
   │  claimed_by = A     │ │  claimed_by = B      │ │  claimed_by = C     │
   │  Scheduler (VT)     │ │  Scheduler (VT)      │ │  Scheduler (VT)     │
   │  ShedLock client    │ │  ShedLock client     │ │  ShedLock client    │
   └─────────────────────┘ └──────────────────────┘ └─────────────────────┘
              │                      │
              └──────────┬───────────┘
                         │
              ┌──────────▼──────────┐
              │  Watchdog / Leader  │
              │  - Detects stuck    │
              │    tasks            │
              │  - Rebalances on    │
              │    join/leave       │
              └─────────────────────┘
```
