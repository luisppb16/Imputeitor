/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.imputar.identity.domain.model.SystemRole;
import com.imputar.projects.domain.model.Project;
import com.imputar.projects.domain.repository.ProjectRepository;
import com.imputar.shared.infrastructure.test.AbstractIntegrationTest;
import com.imputar.timetracking.application.dto.BulkApprovalRequest;
import com.imputar.timetracking.application.dto.EntryLine;
import com.imputar.timetracking.application.dto.SaveEntriesRequest;
import com.imputar.timetracking.application.dto.UpdateTimeEntryRequest;
import com.imputar.timetracking.domain.model.TimeEntryStatus;
import com.imputar.timetracking.domain.repository.TimeEntryRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;

@AutoConfigureMockMvc
class ApprovalIT extends AbstractIntegrationTest {

  private static final String ADMIN_PASSWORD = "AdminPass123";
  private static final String USER_EMPLOYEE_NUMBER = "900002";
  private static final String USER_PASSWORD = "UserPass123";

  @Autowired private ProjectRepository projectRepository;

  @Autowired private TimeEntryRepository timeEntryRepository;

  private String adminToken;
  private String userToken;
  private String entryId;
  private Project project;

  @BeforeEach
  void setUp() throws Exception {
    timeEntryRepository.deleteAll();
    activateAdmin(ADMIN_PASSWORD);
    if (userRepository.findByEmployeeNumber(USER_EMPLOYEE_NUMBER).isEmpty()) {
      createActiveUser(USER_EMPLOYEE_NUMBER, USER_PASSWORD, SystemRole.USER);
    }
    adminToken = "Bearer " + login("000001", ADMIN_PASSWORD);
    userToken = "Bearer " + login(USER_EMPLOYEE_NUMBER, USER_PASSWORD);

    project =
        projectRepository
            .findByCode("PR-APPROVAL")
            .orElseGet(() ->
                projectRepository.save(new Project("PR-APPROVAL", "Aprobaciones", "Descripcion")));

    EntryLine line = new EntryLine();
    line.setProjectId(project.getId());
    line.setEntryDate(LocalDate.now());
    line.setHours(new BigDecimal("4.0"));
    line.setNotes("Pendiente de aprobacion");
    SaveEntriesRequest saveRequest = new SaveEntriesRequest(List.of(line));

    String response =
        mockMvc
            .perform(
                post("/api/time-entries")
                    .header("Authorization", userToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(saveRequest)))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

    entryId =
        objectMapper.readTree(response).path("data").path("saved").get(0).path("id").asString();
  }

  @Test
  void shouldApproveAndCloseAnEntry() throws Exception {
    mockMvc
        .perform(
            patch("/api/time-entries/approval")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(approvalRequest("APPROVED", null))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[0].status").value("APPROVED"));

    assertThat(timeEntryRepository.findById(UUID.fromString(entryId)).orElseThrow().getStatus())
        .isEqualTo(TimeEntryStatus.APPROVED);

    mockMvc
        .perform(
            patch("/api/time-entries/approval")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(approvalRequest("CLOSED", null))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[0].status").value("CLOSED"));
  }

  @Test
  void shouldRequireReasonWhenRejecting() throws Exception {
    mockMvc
        .perform(
            patch("/api/time-entries/approval")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(approvalRequest("REJECTED", null))))
        .andExpect(status().isBadRequest());

    mockMvc
        .perform(
            patch("/api/time-entries/approval")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        approvalRequest("REJECTED", "Horas incorrectas"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[0].status").value("REJECTED"))
        .andExpect(jsonPath("$.data[0].rejectionReason").value("Horas incorrectas"));
  }

  @Test
  void shouldDenyOwnerEditingApprovedEntry() throws Exception {
    approveEntry();

    UpdateTimeEntryRequest update = new UpdateTimeEntryRequest();
    update.setHours(new BigDecimal("3.0"));

    mockMvc
        .perform(
            put("/api/time-entries/" + entryId)
                .header("Authorization", userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(update)))
        .andExpect(status().isForbidden());
  }

  @Test
  void shouldLetAdminEditApprovedEntryWithReason() throws Exception {
    approveEntry();

    UpdateTimeEntryRequest update = new UpdateTimeEntryRequest();
    update.setHours(new BigDecimal("3.0"));
    update.setReason("Cuadre de horas");

    mockMvc
        .perform(
            put("/api/time-entries/" + entryId)
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(update)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.hours").value(3.0));

    UpdateTimeEntryRequest withoutReason = new UpdateTimeEntryRequest();
    withoutReason.setHours(new BigDecimal("2.0"));

    mockMvc
        .perform(
            put("/api/time-entries/" + entryId)
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(withoutReason)))
        .andExpect(status().isBadRequest());
  }

  @Test
  void shouldLetOwnerEditPendingEntry() throws Exception {
    UpdateTimeEntryRequest update = new UpdateTimeEntryRequest();
    update.setHours(new BigDecimal("3.0"));

    mockMvc
        .perform(
            put("/api/time-entries/" + entryId)
                .header("Authorization", userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(update)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("PENDING"));
  }

  private BulkApprovalRequest approvalRequest(String status, String reason) {
    BulkApprovalRequest request = new BulkApprovalRequest();
    request.setEntryIds(List.of(UUID.fromString(entryId)));
    request.setStatus(TimeEntryStatus.valueOf(status));
    request.setReason(reason);
    return request;
  }

  private void approveEntry() throws Exception {
    mockMvc
        .perform(
            patch("/api/time-entries/approval")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(approvalRequest("APPROVED", null))))
        .andExpect(status().isOk());
  }
}
