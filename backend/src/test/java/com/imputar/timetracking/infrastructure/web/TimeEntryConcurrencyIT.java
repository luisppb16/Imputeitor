/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.timetracking.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import com.imputar.projects.domain.model.Project;
import com.imputar.projects.domain.model.WeeklyTargetConfig;
import com.imputar.projects.domain.repository.WeeklyTargetConfigRepository;
import com.imputar.shared.infrastructure.test.AbstractIntegrationTest;
import com.imputar.timetracking.application.dto.BulkApprovalRequest;
import com.imputar.timetracking.application.dto.EntryLine;
import com.imputar.timetracking.application.dto.SaveEntriesRequest;
import com.imputar.timetracking.domain.model.TimeEntry;
import com.imputar.timetracking.domain.model.TimeEntryStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

@AutoConfigureMockMvc
class TimeEntryConcurrencyIT extends AbstractIntegrationTest {

  private static final String USER_EMPLOYEE = "951001";
  private static final String USER_PASSWORD = "UserPass123";
  private static final String FIRST_ADMIN_EMPLOYEE = "951002";
  private static final String SECOND_ADMIN_EMPLOYEE = "951003";
  private static final String ADMIN_PASSWORD = "AdminPass123";

  @Autowired private WeeklyTargetConfigRepository weeklyTargetConfigRepository;

  private User user;
  private Project firstProject;
  private Project secondProject;
  private String userBearer;
  private String firstAdminBearer;
  private String secondAdminBearer;

  @BeforeEach
  void setUp() throws Exception {
    user = createActiveUser(USER_EMPLOYEE, USER_PASSWORD, SystemRole.USER);
    createActiveUser(FIRST_ADMIN_EMPLOYEE, ADMIN_PASSWORD, SystemRole.ADMIN);
    createActiveUser(SECOND_ADMIN_EMPLOYEE, ADMIN_PASSWORD, SystemRole.ADMIN);
    userBearer = bearer(USER_EMPLOYEE, USER_PASSWORD);
    firstAdminBearer = bearer(FIRST_ADMIN_EMPLOYEE, ADMIN_PASSWORD);
    secondAdminBearer = bearer(SECOND_ADMIN_EMPLOYEE, ADMIN_PASSWORD);
    firstProject = createProject("CONC-A", "Concurrencia A");
    secondProject = createProject("CONC-B", "Concurrencia B");
    configureWeeklyTarget();
    deleteEntriesOfUser();
  }

  @AfterEach
  void tearDown() {
    deleteEntriesOfUser();
    configureWeeklyTarget();
  }

  @Test
  void shouldPersistOnlyOneEntryWhenTwoIdenticalRequestsArriveTogether() throws Exception {
    LocalDate date = LocalDate.now();
    String body = objectMapper.writeValueAsString(saveRequest(firstProject.getId(), date, "2.0"));

    List<Integer> statuses =
        runConcurrently(
            List.of(() -> postEntries(body, userBearer), () -> postEntries(body, userBearer)));

    assertThat(statuses.stream().filter(status -> status == 200).count()).isEqualTo(1L);
    assertThat(statuses.stream().filter(status -> status == 400 || status == 409).count())
        .isEqualTo(1L);
    assertThat(entriesOfUser()).hasSize(1);
  }

  @Test
  void shouldRejectTheSecondConcurrentEntryWhenTheDailyMaximumWouldBeExceeded() throws Exception {
    LocalDate date = LocalDate.now();
    String firstBody =
        objectMapper.writeValueAsString(saveRequest(firstProject.getId(), date, "6.0"));
    String secondBody =
        objectMapper.writeValueAsString(saveRequest(secondProject.getId(), date, "6.0"));

    List<Integer> statuses =
        runConcurrently(
            List.of(
                () -> postEntries(firstBody, userBearer),
                () -> postEntries(secondBody, userBearer)));

    assertThat(statuses.stream().filter(status -> status == 200).count()).isEqualTo(1L);
    assertThat(statuses.stream().filter(status -> status == 400 || status == 409).count())
        .isEqualTo(1L);
    assertThat(entriesOfUser()).hasSize(1);
    assertThat(entriesOfUser().getFirst().getHours()).isEqualByComparingTo("6.0");
  }

  @Test
  void shouldAllowOnlyOneApprovalWhenTwoAdminsApproveTheSameEntry() throws Exception {
    TimeEntry entry = createTimeEntry(user, firstProject, LocalDate.now(), new BigDecimal("2.0"));
    String body = objectMapper.writeValueAsString(approvalRequest(entry.getId()));

    List<Integer> statuses =
        runConcurrently(
            List.of(
                () -> patchApproval(body, firstAdminBearer),
                () -> patchApproval(body, secondAdminBearer)));

    assertThat(statuses.stream().filter(status -> status == 200).count()).isEqualTo(1L);
    assertThat(statuses.stream().filter(status -> status == 400).count()).isEqualTo(1L);

    TimeEntry approved = timeEntryRepository.findById(entry.getId()).orElseThrow();
    assertThat(approved.getStatus()).isEqualTo(TimeEntryStatus.APPROVED);
    assertThat(approved.getReviewedBy()).isNotNull();
  }

  private List<Integer> runConcurrently(List<Callable<Integer>> actions) throws Exception {
    ExecutorService executor = Executors.newFixedThreadPool(actions.size());
    CountDownLatch ready = new CountDownLatch(actions.size());
    CountDownLatch start = new CountDownLatch(1);
    try {
      List<Future<Integer>> futures = new ArrayList<>();
      for (Callable<Integer> action : actions) {
        futures.add(
            executor.submit(() -> {
              ready.countDown();
              start.await();
              return action.call();
            }));
      }
      assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
      start.countDown();

      List<Integer> statuses = new ArrayList<>();
      for (Future<Integer> future : futures) {
        statuses.add(future.get(15, TimeUnit.SECONDS));
      }
      return statuses;
    } finally {
      executor.shutdownNow();
    }
  }

  private int postEntries(String body, String bearer) throws Exception {
    return mockMvc
        .perform(
            post("/api/time-entries")
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andReturn()
        .getResponse()
        .getStatus();
  }

  private int patchApproval(String body, String bearer) throws Exception {
    return mockMvc
        .perform(
            patch("/api/time-entries/approval")
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andReturn()
        .getResponse()
        .getStatus();
  }

  private SaveEntriesRequest saveRequest(UUID projectId, LocalDate date, String hours) {
    EntryLine line = new EntryLine();
    line.setProjectId(projectId);
    line.setEntryDate(date);
    line.setHours(new BigDecimal(hours));
    return new SaveEntriesRequest(List.of(line));
  }

  private BulkApprovalRequest approvalRequest(UUID entryId) {
    BulkApprovalRequest request = new BulkApprovalRequest();
    request.setEntryIds(List.of(entryId));
    request.setStatus(TimeEntryStatus.APPROVED);
    return request;
  }

  private List<TimeEntry> entriesOfUser() {
    return timeEntryRepository.findAll().stream()
        .filter(entry -> entry.getUserId().equals(user.getId()))
        .toList();
  }

  private void deleteEntriesOfUser() {
    timeEntryRepository.deleteAll(entriesOfUser());
  }

  private void configureWeeklyTarget() {
    WeeklyTargetConfig config = weeklyTargetConfigRepository.findTopByOrderByIdAsc();
    config.setTargetHours(new BigDecimal("40.0"));
    config.setDailyMaxHours(new BigDecimal("10.0"));
    config.setWarnOnExceed(true);
    weeklyTargetConfigRepository.save(config);
  }
}
