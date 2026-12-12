package com.airp.web.controller;

import com.airp.model.domain.ResearchTask;
import com.airp.model.enums.AgentType;
import com.airp.model.enums.TaskStatus;
import com.airp.task.service.ResearchTaskService;
import com.airp.web.error.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ResearchTaskControllerTest {

    private final ResearchTaskService taskService = mock(ResearchTaskService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new ResearchTaskController(taskService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void submitReturnsQueuedPayload() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        when(taskService.submit(eq(1L), eq("Spring Boot 架构分析"), any(), eq(AgentType.PROJECT_ANALYST), eq(300)))
                .thenReturn(new ResearchTask(10001L, 1L, "Spring Boot 架构分析", "问题", TaskStatus.QUEUED,
                        0, AgentType.PROJECT_ANALYST, 300, null, null, null, now, now, 0));
        mockMvc.perform(post("/api/research/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectId":1,"taskName":"Spring Boot 架构分析","question":"分析当前项目","agentType":"PROJECT_ANALYST","timeoutSeconds":300}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("任务已提交"))
                .andExpect(jsonPath("$.data.taskId").value(10001))
                .andExpect(jsonPath("$.data.status").value("QUEUED"));
    }

    @Test
    void invalidBodyReturnsValidationCode() throws Exception {
        mockMvc.perform(post("/api/research/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectId":1,"taskName":"缺少问题","agentType":"PROJECT_ANALYST"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }
}
