# Task Manager API Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a Spring Boot REST API with CRUD de tâches, filtrage par statut, Basic Auth et containerisation Docker.

**Architecture:** Layered architecture (Controller → Service → Repository) avec DTOs explicites. L'entité JPA `Task` ne sort jamais du service — `TaskRequest`/`TaskResponse` gèrent les échanges HTTP. Un `@RestControllerAdvice` centralise la gestion d'erreurs.

**Tech Stack:** Java 21 · Spring Boot 3.3.4 · Spring Data JPA · Spring Security · PostgreSQL (runtime) · H2 (tests) · Lombok · Maven · Docker

---

## File Map

| Fichier | Rôle |
|---------|------|
| `pom.xml` | Dépendances Maven + plugins |
| `TaskManagerApplication.java` | Point d'entrée Spring Boot |
| `model/TaskStatus.java` | Enum `TODO \| IN_PROGRESS \| DONE` |
| `model/Task.java` | Entité JPA mappée à la table `tasks` |
| `repository/TaskRepository.java` | Interface Spring Data JPA + findByStatus |
| `dto/TaskRequest.java` | DTO entrant (create/update), validation Bean |
| `dto/TaskResponse.java` | DTO sortant construit depuis `Task` |
| `exception/TaskNotFoundException.java` | RuntimeException pour 404 |
| `exception/ErrorResponse.java` | Record JSON pour les erreurs |
| `exception/GlobalExceptionHandler.java` | `@RestControllerAdvice` centralisant les erreurs |
| `service/TaskService.java` | Logique métier + mapping DTO |
| `config/SecurityConfig.java` | Basic Auth via Spring Security |
| `controller/TaskController.java` | Endpoints REST `/api/tasks` |
| `resources/application.yml` | Config principale (PostgreSQL, sécurité, actuator) |
| `resources/application-test.yml` | Config test (H2 en mémoire) |
| `test/.../TaskControllerTest.java` | Tests d'intégration MockMvc |
| `Dockerfile` | Multi-stage build Maven → JRE slim |
| `docker-compose.yml` | Services `app` + `postgres` |
| `.gitignore` | Exclure target/, .env, IDE files |

---

## Task 1 — Bootstrap du projet Maven

**Files:**
- Create: `pom.xml`
- Create: `src/main/java/com/devops/taskmanager/TaskManagerApplication.java`
- Create: `.gitignore`

- [ ] **Step 1 : Créer `pom.xml`**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>3.3.4</version>
        <relativePath/>
    </parent>

    <groupId>com.devops</groupId>
    <artifactId>task-manager</artifactId>
    <version>0.0.1-SNAPSHOT</version>
    <name>task-manager</name>
    <description>Mini Trello - Task Manager API</description>

    <properties>
        <java.version>21</java.version>
    </properties>

    <dependencies>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-jpa</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-security</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-actuator</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-validation</artifactId>
        </dependency>
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <optional>true</optional>
        </dependency>
        <dependency>
            <groupId>org.postgresql</groupId>
            <artifactId>postgresql</artifactId>
            <scope>runtime</scope>
        </dependency>
        <dependency>
            <groupId>com.h2database</groupId>
            <artifactId>h2</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
        <dependency>
            <groupId>org.springframework.security</groupId>
            <artifactId>spring-security-test</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
                <configuration>
                    <excludes>
                        <exclude>
                            <groupId>org.projectlombok</groupId>
                            <artifactId>lombok</artifactId>
                        </exclude>
                    </excludes>
                </configuration>
            </plugin>
        </plugins>
    </build>
</project>
```

- [ ] **Step 2 : Créer la classe principale**

`src/main/java/com/devops/taskmanager/TaskManagerApplication.java`
```java
package com.devops.taskmanager;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class TaskManagerApplication {
    public static void main(String[] args) {
        SpringApplication.run(TaskManagerApplication.class, args);
    }
}
```

- [ ] **Step 3 : Créer `.gitignore`**

```gitignore
target/
*.class
*.jar
*.war
.env
.idea/
*.iml
.vscode/
.DS_Store
```

- [ ] **Step 4 : Vérifier que Maven télécharge les dépendances**

```bash
cd minit_trello
mvn dependency:resolve -q
```
Attendu : `BUILD SUCCESS` (peut prendre quelques minutes au premier lancement)

- [ ] **Step 5 : Commit**

```bash
git add pom.xml src/ .gitignore
git commit -m "chore: bootstrap Spring Boot project"
```

---

## Task 2 — Modèle de données

**Files:**
- Create: `src/main/java/com/devops/taskmanager/model/TaskStatus.java`
- Create: `src/main/java/com/devops/taskmanager/model/Task.java`

- [ ] **Step 1 : Créer l'enum `TaskStatus`**

`src/main/java/com/devops/taskmanager/model/TaskStatus.java`
```java
package com.devops.taskmanager.model;

public enum TaskStatus {
    TODO, IN_PROGRESS, DONE
}
```

- [ ] **Step 2 : Créer l'entité JPA `Task`**

`src/main/java/com/devops/taskmanager/model/Task.java`
```java
package com.devops.taskmanager.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "tasks")
@Getter
@Setter
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskStatus status = TaskStatus.TODO;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;
}
```

- [ ] **Step 3 : Commit**

```bash
git add src/main/java/com/devops/taskmanager/model/
git commit -m "feat: add Task entity and TaskStatus enum"
```

---

## Task 3 — Repository

**Files:**
- Create: `src/main/java/com/devops/taskmanager/repository/TaskRepository.java`

- [ ] **Step 1 : Créer `TaskRepository`**

`src/main/java/com/devops/taskmanager/repository/TaskRepository.java`
```java
package com.devops.taskmanager.repository;

import com.devops.taskmanager.model.Task;
import com.devops.taskmanager.model.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID> {
    List<Task> findByStatus(TaskStatus status);
}
```

- [ ] **Step 2 : Commit**

```bash
git add src/main/java/com/devops/taskmanager/repository/
git commit -m "feat: add TaskRepository with findByStatus"
```

---

## Task 4 — DTOs et gestion d'erreurs

**Files:**
- Create: `src/main/java/com/devops/taskmanager/dto/TaskRequest.java`
- Create: `src/main/java/com/devops/taskmanager/dto/TaskResponse.java`
- Create: `src/main/java/com/devops/taskmanager/exception/TaskNotFoundException.java`
- Create: `src/main/java/com/devops/taskmanager/exception/ErrorResponse.java`
- Create: `src/main/java/com/devops/taskmanager/exception/GlobalExceptionHandler.java`

- [ ] **Step 1 : Créer `TaskRequest`**

`src/main/java/com/devops/taskmanager/dto/TaskRequest.java`
```java
package com.devops.taskmanager.dto;

import com.devops.taskmanager.model.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TaskRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 255, message = "Title must not exceed 255 characters")
    private String title;

    private String description;

    private TaskStatus status = TaskStatus.TODO;
}
```

- [ ] **Step 2 : Créer `TaskResponse`**

`src/main/java/com/devops/taskmanager/dto/TaskResponse.java`
```java
package com.devops.taskmanager.dto;

import com.devops.taskmanager.model.Task;
import com.devops.taskmanager.model.TaskStatus;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
public class TaskResponse {

    private final UUID id;
    private final String title;
    private final String description;
    private final TaskStatus status;
    private final LocalDateTime createdAt;
    private final LocalDateTime updatedAt;

    public TaskResponse(Task task) {
        this.id = task.getId();
        this.title = task.getTitle();
        this.description = task.getDescription();
        this.status = task.getStatus();
        this.createdAt = task.getCreatedAt();
        this.updatedAt = task.getUpdatedAt();
    }
}
```

- [ ] **Step 3 : Créer `TaskNotFoundException`**

`src/main/java/com/devops/taskmanager/exception/TaskNotFoundException.java`
```java
package com.devops.taskmanager.exception;

import java.util.UUID;

public class TaskNotFoundException extends RuntimeException {
    public TaskNotFoundException(UUID id) {
        super("Task not found: " + id);
    }
}
```

- [ ] **Step 4 : Créer `ErrorResponse`**

`src/main/java/com/devops/taskmanager/exception/ErrorResponse.java`
```java
package com.devops.taskmanager.exception;

public record ErrorResponse(int status, String message) {}
```

- [ ] **Step 5 : Créer `GlobalExceptionHandler`**

`src/main/java/com/devops/taskmanager/exception/GlobalExceptionHandler.java`
```java
package com.devops.taskmanager.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(TaskNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(TaskNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse(404, ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .findFirst()
                .orElse("Validation failed");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(400, message));
    }
}
```

- [ ] **Step 6 : Commit**

```bash
git add src/main/java/com/devops/taskmanager/dto/ src/main/java/com/devops/taskmanager/exception/
git commit -m "feat: add DTOs and centralized error handling"
```

---

## Task 5 — Service

**Files:**
- Create: `src/main/java/com/devops/taskmanager/service/TaskService.java`

- [ ] **Step 1 : Créer `TaskService`**

`src/main/java/com/devops/taskmanager/service/TaskService.java`
```java
package com.devops.taskmanager.service;

import com.devops.taskmanager.dto.TaskRequest;
import com.devops.taskmanager.dto.TaskResponse;
import com.devops.taskmanager.exception.TaskNotFoundException;
import com.devops.taskmanager.model.Task;
import com.devops.taskmanager.model.TaskStatus;
import com.devops.taskmanager.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TaskService {

    private final TaskRepository taskRepository;

    public List<TaskResponse> findAll(TaskStatus status) {
        List<Task> tasks = (status != null)
                ? taskRepository.findByStatus(status)
                : taskRepository.findAll();
        return tasks.stream().map(TaskResponse::new).toList();
    }

    public TaskResponse findById(UUID id) {
        return taskRepository.findById(id)
                .map(TaskResponse::new)
                .orElseThrow(() -> new TaskNotFoundException(id));
    }

    public TaskResponse create(TaskRequest request) {
        Task task = new Task();
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        if (request.getStatus() != null) {
            task.setStatus(request.getStatus());
        }
        return new TaskResponse(taskRepository.save(task));
    }

    public TaskResponse update(UUID id, TaskRequest request) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new TaskNotFoundException(id));
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        if (request.getStatus() != null) {
            task.setStatus(request.getStatus());
        }
        return new TaskResponse(taskRepository.save(task));
    }

    public void delete(UUID id) {
        if (!taskRepository.existsById(id)) {
            throw new TaskNotFoundException(id);
        }
        taskRepository.deleteById(id);
    }
}
```

- [ ] **Step 2 : Commit**

```bash
git add src/main/java/com/devops/taskmanager/service/
git commit -m "feat: add TaskService with full CRUD and status filter"
```

---

## Task 6 — Sécurité

**Files:**
- Create: `src/main/java/com/devops/taskmanager/config/SecurityConfig.java`

- [ ] **Step 1 : Créer `SecurityConfig`**

`src/main/java/com/devops/taskmanager/config/SecurityConfig.java`
```java
package com.devops.taskmanager.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

import static org.springframework.security.config.Customizer.withDefaults;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${app.security.username:admin}")
    private String username;

    @Value("${app.security.password:admin123}")
    private String password;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health").permitAll()
                .anyRequest().authenticated()
            )
            .httpBasic(withDefaults());
        return http.build();
    }

    @Bean
    public UserDetailsService userDetailsService(PasswordEncoder encoder) {
        return new InMemoryUserDetailsManager(
            User.withUsername(username)
                .password(encoder.encode(password))
                .roles("USER")
                .build()
        );
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
```

- [ ] **Step 2 : Commit**

```bash
git add src/main/java/com/devops/taskmanager/config/
git commit -m "feat: add Spring Security Basic Auth configuration"
```

---

## Task 7 — Controller REST

**Files:**
- Create: `src/main/java/com/devops/taskmanager/controller/TaskController.java`

- [ ] **Step 1 : Créer `TaskController`**

`src/main/java/com/devops/taskmanager/controller/TaskController.java`
```java
package com.devops.taskmanager.controller;

import com.devops.taskmanager.dto.TaskRequest;
import com.devops.taskmanager.dto.TaskResponse;
import com.devops.taskmanager.model.TaskStatus;
import com.devops.taskmanager.service.TaskService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    @GetMapping
    public List<TaskResponse> getAll(@RequestParam(required = false) TaskStatus status) {
        return taskService.findAll(status);
    }

    @GetMapping("/{id}")
    public TaskResponse getById(@PathVariable UUID id) {
        return taskService.findById(id);
    }

    @PostMapping
    public ResponseEntity<TaskResponse> create(@Valid @RequestBody TaskRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(taskService.create(request));
    }

    @PutMapping("/{id}")
    public TaskResponse update(@PathVariable UUID id, @Valid @RequestBody TaskRequest request) {
        return taskService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        taskService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
```

- [ ] **Step 2 : Commit**

```bash
git add src/main/java/com/devops/taskmanager/controller/
git commit -m "feat: add TaskController REST endpoints"
```

---

## Task 8 — Configuration

**Files:**
- Create: `src/main/resources/application.yml`
- Create: `src/test/resources/application-test.yml`

- [ ] **Step 1 : Créer `application.yml`**

`src/main/resources/application.yml`
```yaml
spring:
  datasource:
    url: ${DB_URL:jdbc:postgresql://localhost:5432/taskmanager}
    username: ${DB_USERNAME:postgres}
    password: ${DB_PASSWORD:postgres}
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: false
    properties:
      hibernate:
        format_sql: true
        dialect: org.hibernate.dialect.PostgreSQLDialect

app:
  security:
    username: ${APP_USERNAME:admin}
    password: ${APP_PASSWORD:admin123}

management:
  endpoints:
    web:
      exposure:
        include: health
  endpoint:
    health:
      show-details: always

server:
  port: 8080
```

- [ ] **Step 2 : Créer `application-test.yml`**

`src/test/resources/application-test.yml`
```yaml
spring:
  datasource:
    url: jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1
    driver-class-name: org.h2.Driver
    username: sa
    password:
  jpa:
    hibernate:
      ddl-auto: create-drop
    database-platform: org.hibernate.dialect.H2Dialect
  h2:
    console:
      enabled: false

app:
  security:
    username: testuser
    password: testpass
```

- [ ] **Step 3 : Commit**

```bash
git add src/main/resources/ src/test/resources/
git commit -m "chore: add application configuration files"
```

---

## Task 9 — Tests d'intégration

**Files:**
- Create: `src/test/java/com/devops/taskmanager/controller/TaskControllerTest.java`

- [ ] **Step 1 : Écrire les tests**

`src/test/java/com/devops/taskmanager/controller/TaskControllerTest.java`
```java
package com.devops.taskmanager.controller;

import com.devops.taskmanager.dto.TaskRequest;
import com.devops.taskmanager.model.TaskStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TaskControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    // Helper : crée une tâche et retourne son id
    private String createTask(String title, TaskStatus status) throws Exception {
        TaskRequest req = new TaskRequest();
        req.setTitle(title);
        req.setStatus(status);
        MvcResult result = mockMvc.perform(post("/api/tasks")
                .with(httpBasic("testuser", "testpass"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    @Test
    void createTask_returnsCreated() throws Exception {
        TaskRequest req = new TaskRequest();
        req.setTitle("Test task");
        req.setStatus(TaskStatus.TODO);

        mockMvc.perform(post("/api/tasks")
                .with(httpBasic("testuser", "testpass"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.title").value("Test task"))
                .andExpect(jsonPath("$.status").value("TODO"));
    }

    @Test
    void createTask_withBlankTitle_returns400() throws Exception {
        TaskRequest req = new TaskRequest();
        req.setTitle("");

        mockMvc.perform(post("/api/tasks")
                .with(httpBasic("testuser", "testpass"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void listTasks_returnsAll() throws Exception {
        createTask("Task A", TaskStatus.TODO);
        createTask("Task B", TaskStatus.IN_PROGRESS);

        mockMvc.perform(get("/api/tasks")
                .with(httpBasic("testuser", "testpass")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void listTasks_filterByStatus_returnOnlyMatching() throws Exception {
        createTask("Task A", TaskStatus.TODO);
        createTask("Task B", TaskStatus.DONE);

        mockMvc.perform(get("/api/tasks?status=TODO")
                .with(httpBasic("testuser", "testpass")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("TODO"));
    }

    @Test
    void getById_existingTask_returnsTask() throws Exception {
        String id = createTask("Find me", TaskStatus.TODO);

        mockMvc.perform(get("/api/tasks/" + id)
                .with(httpBasic("testuser", "testpass")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Find me"));
    }

    @Test
    void getById_unknownId_returns404() throws Exception {
        mockMvc.perform(get("/api/tasks/00000000-0000-0000-0000-000000000000")
                .with(httpBasic("testuser", "testpass")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void updateTask_changesFields() throws Exception {
        String id = createTask("Old title", TaskStatus.TODO);

        TaskRequest update = new TaskRequest();
        update.setTitle("New title");
        update.setStatus(TaskStatus.IN_PROGRESS);

        mockMvc.perform(put("/api/tasks/" + id)
                .with(httpBasic("testuser", "testpass"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("New title"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    void deleteTask_removesTask() throws Exception {
        String id = createTask("To delete", TaskStatus.TODO);

        mockMvc.perform(delete("/api/tasks/" + id)
                .with(httpBasic("testuser", "testpass")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/" + id)
                .with(httpBasic("testuser", "testpass")))
                .andExpect(status().isNotFound());
    }

    @Test
    void unauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void healthEndpoint_isPublic() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }
}
```

- [ ] **Step 2 : Lancer les tests**

```bash
mvn test
```
Attendu : `BUILD SUCCESS`, 10 tests passed, 0 failures

- [ ] **Step 3 : Commit**

```bash
git add src/test/
git commit -m "test: add integration tests for TaskController"
```

---

## Task 10 — Docker

**Files:**
- Create: `Dockerfile`
- Create: `docker-compose.yml`

- [ ] **Step 1 : Créer le `Dockerfile` multi-stage**

`Dockerfile`
```dockerfile
# Stage 1: Build
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn package -DskipTests -B

# Stage 2: Runtime
FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
```

- [ ] **Step 2 : Créer `docker-compose.yml`**

`docker-compose.yml`
```yaml
version: '3.8'

services:
  postgres:
    image: postgres:16-alpine
    container_name: taskmanager-db
    environment:
      POSTGRES_DB: taskmanager
      POSTGRES_USER: ${DB_USERNAME:-postgres}
      POSTGRES_PASSWORD: ${DB_PASSWORD:-postgres}
    volumes:
      - postgres_data:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${DB_USERNAME:-postgres}"]
      interval: 10s
      timeout: 5s
      retries: 5

  app:
    build: .
    container_name: taskmanager-app
    ports:
      - "8080:8080"
    environment:
      DB_URL: jdbc:postgresql://postgres:5432/taskmanager
      DB_USERNAME: ${DB_USERNAME:-postgres}
      DB_PASSWORD: ${DB_PASSWORD:-postgres}
      APP_USERNAME: ${APP_USERNAME:-admin}
      APP_PASSWORD: ${APP_PASSWORD:-admin123}
    depends_on:
      postgres:
        condition: service_healthy

volumes:
  postgres_data:
```

- [ ] **Step 3 : Vérifier que le build Docker fonctionne**

```bash
docker build -t task-manager:local .
```
Attendu : `Successfully built <image_id>`

- [ ] **Step 4 : Vérifier que docker compose démarre**

```bash
docker compose up -d
```
Attendre ~10 secondes puis :
```bash
curl http://localhost:8080/actuator/health
```
Attendu : `{"status":"UP",...}`

Arrêter ensuite :
```bash
docker compose down
```

- [ ] **Step 5 : Commit final**

```bash
git add Dockerfile docker-compose.yml
git commit -m "feat: add multi-stage Dockerfile and docker-compose"
```

- [ ] **Step 6 : Push**

```bash
git push origin main
```
