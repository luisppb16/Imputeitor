/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.infrastructure.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import com.imputar.projects.domain.model.Project;
import com.imputar.shared.infrastructure.test.AbstractIntegrationTest;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

@AutoConfigureMockMvc
class TimeEntryMutationIT extends AbstractIntegrationTest {

  private static final String ADMIN_PASSWORD = "AdminPass123";
  private static final String USER_EMPLOYEE = "910501";
  private static final String USER_PASSWORD = "UserPass123";
  private static final String PROJECT_CODE = "PR-MUT";

  private User user;
  private Project project;
  private String adminBearer;
  private String userBearer;

  @BeforeEach
  void setUp() throws Exception {
    timeEntryRepository.deleteAll();
    activateAdmin(ADMIN_PASSWORD);
    user = createActiveUser(USER_EMPLOYEE, USER_PASSWORD, SystemRole.USER);
    adminBearer = bearer("000001", ADMIN_PASSWORD);
    userBearer = bearer(USER_EMPLOYEE, USER_PASSWORD);
    project = createProject(PROJECT_CODE, "Mutaciones");
  }

  @AfterEach
  void tearDown() {
    timeEntryRepository.deleteAll();
  }

  @Test
  void shouldLetOwnerUpdatePendingEntry() throws Exception {
    String id = createEntry(userBearer, project.getId(), LocalDate.now(), "4.0");

    mockMvc
        .perform(
            put("/api/time-entries/" + id)
                .header(HttpHeaders.AUTHORIZATION, userBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"hours\":3,\"notes\":\"ajuste\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("PENDING"))
        .andExpect(jsonPath("$.data.hours").value(3.0));
  }

  @Test
  void shouldResetRejectedEntryToPendingWhenOwnerEditsIt() throws Exception {
    String id = createEntry(userBearer, project.getId(), LocalDate.now(), "4.0");
    approveOrReject(id, "REJECTED", "horas incorrectas");

    mockMvc
        .perform(
            put("/api/time-entries/" + id)
                .header(HttpHeaders.AUTHORIZATION, userBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"hours\":2}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("PENDING"));
  }

  @Test
  void shouldLetAdminUpdateApprovedEntryWithReason() throws Exception {
    String id = createEntry(userBearer, project.getId(), LocalDate.now(), "4.0");
    approveOrReject(id, "APPROVED", null);

    mockMvc
        .perform(
            put("/api/time-entries/" + id)
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"hours\":5,\"reason\":\"cuadre\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.hours").value(5.0));
    mockMvc
        .perform(
            put("/api/time-entries/" + id)
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"hours\":6}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void shouldDenyOwnerEditingApprovedEntryAndAllowAdminDeleteWithReason() throws Exception {
    String id = createEntry(userBearer, project.getId(), LocalDate.now(), "4.0");
    approveOrReject(id, "APPROVED", null);

    mockMvc
        .perform(
            put("/api/time-entries/" + id)
                .header(HttpHeaders.AUTHORIZATION, userBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"hours\":2}"))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(delete("/api/time-entries/" + id).header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(
            delete("/api/time-entries/" + id)
                .param("reason", "baja")
                .header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk());
  }

  @Test
  void shouldApproveIndividualEntryWithTheApprovalEndpoint() throws Exception {
    String id = createEntry(userBearer, project.getId(), LocalDate.now(), "4.0");

    mockMvc
        .perform(
            patch("/api/time-entries/" + id + "/approval")
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"APPROVED\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.status").value("APPROVED"));
  }

  @Test
  void shouldValidateBulkApprovalTransitionsAndUnknownIds() throws Exception {
    String first = createEntry(userBearer, project.getId(), LocalDate.now().minusDays(1), "2.0");
    String second = createEntry(userBearer, project.getId(), LocalDate.now(), "3.0");

    mockMvc
        .perform(
            patch("/api/time-entries/approval")
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(approvalBody("[" + quoted(first) + "]", "APPROVED", null)))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            patch("/api/time-entries/approval")
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(approvalBody("[" + quoted(first) + "]", "APPROVED", null)))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(
            patch("/api/time-entries/approval")
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(approvalBody("[" + quoted(second) + "]", "CLOSED", null)))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(
            patch("/api/time-entries/approval")
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(approvalBody("[]", "APPROVED", null)))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(
            patch("/api/time-entries/approval")
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    approvalBody("[\"00000000-0000-0000-0000-000000000000\"]", "APPROVED", null)))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(
            patch("/api/time-entries/approval")
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(approvalBody("[" + quoted(second) + "]", "REJECTED", null)))
        .andExpect(status().isBadRequest());
  }

  @Test
  void shouldDenyOwnerDeletingAndOtherUserUpdating() throws Exception {
    String id = createEntry(userBearer, project.getId(), LocalDate.now(), "4.0");
    User other = createActiveUser("910502", USER_PASSWORD, SystemRole.USER);
    String otherBearer = bearer("910502", USER_PASSWORD);

    mockMvc
        .perform(
            put("/api/time-entries/" + id)
                .header(HttpHeaders.AUTHORIZATION, otherBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"hours\":2}"))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            delete("/api/time-entries/" + id + "?reason=no")
                .header(HttpHeaders.AUTHORIZATION, otherBearer))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(delete("/api/time-entries/" + id).header(HttpHeaders.AUTHORIZATION, userBearer))
        .andExpect(status().isOk());
    org.assertj.core.api.Assertions.assertThat(
            timeEntryRepository.findById(java.util.UUID.fromString(id)))
        .isEmpty();
    org.assertj.core.api.Assertions.assertThat(other.isActive()).isTrue();
  }

  private String createEntry(String bearer, java.util.UUID projectId, LocalDate date, String hours)
      throws Exception {
    String response =
        mockMvc
            .perform(
                post("/api/time-entries")
                    .header(HttpHeaders.AUTHORIZATION, bearer)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        "{\"entries\":[{\"projectId\":\""
                            + projectId
                            + "\",\"entryDate\":\""
                            + date
                            + "\",\"hours\":"
                            + hours
                            + "}]}"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return objectMapper.readTree(response).path("data").path("saved").get(0).path("id").asString();
  }

  private void approveOrReject(String id, String status, String reason) throws Exception {
    mockMvc
        .perform(
            patch("/api/time-entries/approval")
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(approvalBody("[" + quoted(id) + "]", status, reason)))
        .andExpect(status().isOk());
  }

  private String approvalBody(String ids, String status, String reason) {
    String base = "{\"entryIds\":" + ids + ",\"status\":\"" + status + "\"";
    if (reason == null) {
      return base + "}";
    }
    return base + ",\"reason\":\"" + reason + "\"}";
  }

  private String quoted(String value) {
    return "\"" + value + "\"";
  }
}
