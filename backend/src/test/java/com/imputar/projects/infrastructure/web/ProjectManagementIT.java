/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.projects.infrastructure.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.imputar.projects.domain.model.WeeklyTargetConfig;
import com.imputar.projects.domain.repository.WeeklyTargetConfigRepository;
import com.imputar.shared.infrastructure.test.AbstractIntegrationTest;
import java.math.BigDecimal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

@AutoConfigureMockMvc
class ProjectManagementIT extends AbstractIntegrationTest {

  private static final String ADMIN_PASSWORD = "AdminPass123";

  @Autowired private WeeklyTargetConfigRepository weeklyTargetConfigRepository;

  private String adminBearer;

  @BeforeEach
  void setUp() throws Exception {
    activateAdmin(ADMIN_PASSWORD);
    adminBearer = bearer("000001", ADMIN_PASSWORD);
  }

  @AfterEach
  void tearDown() {
    WeeklyTargetConfig config = weeklyTargetConfigRepository.findTopByOrderByIdAsc();
    config.setTargetHours(BigDecimal.valueOf(40));
    config.setDailyMaxHours(BigDecimal.valueOf(10));
    config.setWarnOnExceed(true);
    weeklyTargetConfigRepository.save(config);
  }

  @Test
  void shouldCreateListUpdateAndDeactivateProjects() throws Exception {
    String response =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, adminBearer)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        "{\"code\":\"PR-PROJ\",\"name\":\"Proyecto\",\"description\":\"Desc\",\"weeklyTargetHoursOverride\":35}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.code").value("PR-PROJ"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    String id = objectMapper.readTree(response).path("data").path("id").asString();

    mockMvc
        .perform(get("/api/projects").header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[?(@.code == 'PR-PROJ')]").exists());
    mockMvc
        .perform(get("/api/projects/all").header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[?(@.code == 'PR-PROJ')]").exists());

    mockMvc
        .perform(
            put("/api/projects/" + id)
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"name\":\"Proyecto actualizado\",\"active\":false,\"weeklyTargetHoursOverride\":null}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.active").value(false))
        .andExpect(jsonPath("$.data.weeklyTargetHoursOverride").doesNotExist());

    mockMvc
        .perform(get("/api/projects").header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[?(@.code == 'PR-PROJ')]").doesNotExist());
  }

  @Test
  void shouldRejectDuplicateAndInvalidProjects() throws Exception {
    createProjectRequest("PR-DUP", "Duplicado").andExpect(status().isOk());
    createProjectRequest("PR-DUP", "Duplicado").andExpect(status().isBadRequest());
    createProjectRequest("", "Sin codigo").andExpect(status().isBadRequest());
    mockMvc
        .perform(
            put("/api/projects/00000000-0000-0000-0000-000000000000")
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"No existe\"}"))
        .andExpect(status().isNotFound());
  }

  @Test
  void shouldReadAndUpdateWeeklyConfiguration() throws Exception {
    mockMvc
        .perform(get("/api/projects/config").header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.targetHours").value(40.0));

    mockMvc
        .perform(
            put("/api/projects/config")
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"targetHours\":38,\"dailyMaxHours\":9,\"warnOnExceed\":false}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.targetHours").value(38.0))
        .andExpect(jsonPath("$.data.dailyMaxHours").value(9.0));

    mockMvc
        .perform(get("/api/projects/config").header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.warnOnExceed").value(false));
  }

  @Test
  void shouldImportProjectsFromCsv() throws Exception {
    String csv = "code,name,description,weeklyTargetHoursOverride\nPR-CSV,Proyecto CSV,Desc,35\n";
    MockMultipartFile file =
        new MockMultipartFile("file", "projects.csv", "text/csv", csv.getBytes());

    mockMvc
        .perform(
            multipart("/api/projects/bulk-import")
                .file(file)
                .header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data").value(1));
  }

  private org.springframework.test.web.servlet.ResultActions createProjectRequest(
      String code, String name) throws Exception {
    return mockMvc.perform(
        post("/api/projects")
            .header(HttpHeaders.AUTHORIZATION, adminBearer)
            .contentType(MediaType.APPLICATION_JSON)
            .content(
                "{\"code\":\"" + code + "\",\"name\":\"" + name + "\",\"description\":\"Desc\"}"));
  }
}
