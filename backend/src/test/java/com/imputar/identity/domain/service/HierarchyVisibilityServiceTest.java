/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.imputar.identity.domain.model.HierarchyLink;
import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import com.imputar.identity.domain.repository.HierarchyLinkRepository;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class HierarchyVisibilityServiceTest {

  @Mock private HierarchyLinkRepository hierarchyLinkRepository;

  @InjectMocks private HierarchyVisibilityService service;

  private HierarchyLink link(UUID superiorId, UUID subordinateId) {
    User superior = user(superiorId, "SUP-" + superiorId);
    User subordinate = user(subordinateId, "SUB-" + subordinateId);
    return new HierarchyLink(superior, subordinate, superior);
  }

  private User user(UUID id, String employeeNumber) {
    User user =
        new User(
            employeeNumber,
            employeeNumber + "@example.com",
            "hash",
            employeeNumber,
            null,
            SystemRole.USER);
    ReflectionTestUtils.setField(user, "id", id);
    return user;
  }

  @Nested
  class GetAllSubordinateIds {

    @Test
    void shouldTraverseHierarchyBreadthFirstAndAvoidCycles() {
      UUID managerId = UUID.randomUUID();
      UUID leadId = UUID.randomUUID();
      UUID developerId = UUID.randomUUID();

      when(hierarchyLinkRepository.findSubordinatesOf(managerId))
          .thenReturn(List.of(link(managerId, leadId)));
      when(hierarchyLinkRepository.findSubordinatesOf(leadId))
          .thenReturn(List.of(link(leadId, developerId), link(leadId, managerId)));
      when(hierarchyLinkRepository.findSubordinatesOf(developerId)).thenReturn(List.of());

      assertThat(service.getAllSubordinateIds(managerId))
          .containsExactlyInAnyOrder(leadId, developerId);
    }
  }

  @Nested
  class CanViewUser {

    @Test
    void shouldReturnTrueWhenViewerAndTargetAreTheSameUser() {
      UUID userId = UUID.randomUUID();

      assertThat(service.canViewUser(userId, userId)).isTrue();
    }

    @Test
    void shouldReturnTrueWhenTargetIsSubordinate() {
      UUID viewerId = UUID.randomUUID();
      UUID subordinateId = UUID.randomUUID();
      when(hierarchyLinkRepository.findSubordinatesOf(viewerId))
          .thenReturn(List.of(link(viewerId, subordinateId)));
      when(hierarchyLinkRepository.findSubordinatesOf(subordinateId)).thenReturn(List.of());

      assertThat(service.canViewUser(viewerId, subordinateId)).isTrue();
    }

    @Test
    void shouldReturnFalseWhenTargetIsNotVisible() {
      UUID viewerId = UUID.randomUUID();
      UUID targetId = UUID.randomUUID();
      when(hierarchyLinkRepository.findSubordinatesOf(viewerId)).thenReturn(List.of());

      assertThat(service.canViewUser(viewerId, targetId)).isFalse();
    }
  }

  @Nested
  class GetVisibleUserIds {

    @Test
    void shouldIncludeViewerAndAllSubordinates() {
      UUID viewerId = UUID.randomUUID();
      UUID subordinateId = UUID.randomUUID();
      when(hierarchyLinkRepository.findSubordinatesOf(viewerId))
          .thenReturn(List.of(link(viewerId, subordinateId)));
      when(hierarchyLinkRepository.findSubordinatesOf(subordinateId)).thenReturn(List.of());

      Set<UUID> result = service.getVisibleUserIds(viewerId);

      assertThat(result).containsExactlyInAnyOrder(viewerId, subordinateId);
    }
  }

  @Nested
  class HasSubordinates {

    @Test
    void shouldReturnTrueWhenRepositoryReturnsAtLeastOneLink() {
      UUID viewerId = UUID.randomUUID();
      when(hierarchyLinkRepository.findSubordinatesOf(viewerId))
          .thenReturn(List.of(link(viewerId, UUID.randomUUID())));

      assertThat(service.hasSubordinates(viewerId)).isTrue();
    }

    @Test
    void shouldReturnFalseWhenRepositoryReturnsNoLinks() {
      UUID viewerId = UUID.randomUUID();
      when(hierarchyLinkRepository.findSubordinatesOf(viewerId)).thenReturn(List.of());

      assertThat(service.hasSubordinates(viewerId)).isFalse();
    }
  }
}
