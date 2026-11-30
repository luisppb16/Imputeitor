/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.infrastructure.web;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import com.imputar.identity.domain.repository.HierarchyLinkRepository;
import com.imputar.shared.infrastructure.test.AbstractIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

@AutoConfigureMockMvc
class HierarchyIT extends AbstractIntegrationTest {

  private static final String ADMIN_PASSWORD = "AdminPass123";
  private static final String PASSWORD = "UserPass123";

  @Autowired private HierarchyLinkRepository hierarchyLinkRepository;

  private User superior;
  private User subordinate;
  private User outsider;
  private String adminBearer;
  private String superiorBearer;
  private String outsiderBearer;

  @BeforeEach
  void setUp() throws Exception {
    hierarchyLinkRepository.deleteAll();
    activateAdmin(ADMIN_PASSWORD);
    superior = createActiveUser("910801", PASSWORD, SystemRole.USER);
    subordinate = createActiveUser("910802", PASSWORD, SystemRole.USER);
    outsider = createActiveUser("910803", PASSWORD, SystemRole.USER);
    adminBearer = bearer("000001", ADMIN_PASSWORD);
    superiorBearer = bearer("910801", PASSWORD);
    outsiderBearer = bearer("910803", PASSWORD);
  }

  @AfterEach
  void tearDown() {
    hierarchyLinkRepository.deleteAll();
  }

  @Test
  void shouldCreateListAndDeleteHierarchyLinks() throws Exception {
    String response =
        mockMvc
            .perform(
                post("/api/hierarchy/links")
                    .header(HttpHeaders.AUTHORIZATION, adminBearer)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(linkBody(superior.getId(), subordinate.getId())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.superiorId").value(superior.getId().toString()))
            .andReturn()
            .getResponse()
            .getContentAsString();
    String linkId = objectMapper.readTree(response).path("data").path("id").asString();

    mockMvc
        .perform(get("/api/hierarchy").header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[?(@.id == '" + linkId + "')]").exists());

    mockMvc
        .perform(
            delete("/api/hierarchy/links/" + linkId).header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/hierarchy").header(HttpHeaders.AUTHORIZATION, adminBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[?(@.id == '" + linkId + "')]").doesNotExist());
  }

  @Test
  void shouldRejectSelfLinksAndDuplicates() throws Exception {
    mockMvc
        .perform(
            post("/api/hierarchy/links")
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(linkBody(superior.getId(), superior.getId())))
        .andExpect(status().isBadRequest());

    mockMvc
        .perform(
            post("/api/hierarchy/links")
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(linkBody(superior.getId(), subordinate.getId())))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            post("/api/hierarchy/links")
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(linkBody(superior.getId(), subordinate.getId())))
        .andExpect(status().isBadRequest());
  }

  @Test
  void shouldExposeSubordinatesAndHasSubordinates() throws Exception {
    mockMvc
        .perform(
            post("/api/hierarchy/links")
                .header(HttpHeaders.AUTHORIZATION, adminBearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(linkBody(superior.getId(), subordinate.getId())))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/users/my-subordinates").header(HttpHeaders.AUTHORIZATION, superiorBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data", hasItem(subordinate.getId().toString())));
    mockMvc
        .perform(
            get("/api/users/has-subordinates").header(HttpHeaders.AUTHORIZATION, superiorBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data").value(true));
    mockMvc
        .perform(
            get("/api/hierarchy/subordinates/" + superior.getId())
                .header(HttpHeaders.AUTHORIZATION, superiorBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data[0].subordinateId").value(subordinate.getId().toString()));
  }

  @Test
  void shouldDenyHierarchyQueriesForOtherUsers() throws Exception {
    mockMvc
        .perform(
            get("/api/hierarchy/subordinates/" + superior.getId())
                .header(HttpHeaders.AUTHORIZATION, outsiderBearer))
        .andExpect(status().isForbidden());
  }

  private String linkBody(java.util.UUID superiorId, java.util.UUID subordinateId) {
    return "{\"superiorId\":\"" + superiorId + "\",\"subordinateId\":\"" + subordinateId + "\"}";
  }
}
