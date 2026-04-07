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
