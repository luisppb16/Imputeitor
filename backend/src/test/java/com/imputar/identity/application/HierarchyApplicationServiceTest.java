/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.imputar.identity.application.dto.CreateHierarchyLinkRequest;
import com.imputar.identity.application.dto.HierarchyLinkDto;
import com.imputar.identity.domain.model.HierarchyLink;
import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import com.imputar.identity.domain.repository.HierarchyHistoryRepository;
import com.imputar.identity.domain.repository.HierarchyLinkRepository;
import com.imputar.identity.domain.repository.UserRepository;
import com.imputar.reporting.application.AuditApplicationService;
import com.imputar.reporting.application.AuditLogEntry;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class HierarchyApplicationServiceTest {

  @Mock private HierarchyLinkRepository hierarchyLinkRepository;

  @Mock private HierarchyHistoryRepository hierarchyHistoryRepository;

  @Mock private UserRepository userRepository;

  @Mock private AuditApplicationService auditApplicationService;

  @InjectMocks private HierarchyApplicationService service;

  private CreateHierarchyLinkRequest request(UUID superiorId, UUID subordinateId) {
    CreateHierarchyLinkRequest request = new CreateHierarchyLinkRequest();
    request.setSuperiorId(superiorId);
    request.setSubordinateId(subordinateId);
    return request;
  }

  private HierarchyLink link(UUID superiorId, UUID subordinateId) {
    return new HierarchyLink(
        user(superiorId, "SUP-" + superiorId),
        user(subordinateId, "SUB-" + subordinateId),
        user(UUID.randomUUID(), "ADM-1"));
  }

  private User user(UUID id, String employeeNumber) {
    User user =
        new User(
            employeeNumber,
            employeeNumber.toLowerCase() + "@example.com",
            "hash",
            employeeNumber,
            null,
            SystemRole.ADMIN);
    ReflectionTestUtils.setField(user, "id", id);
    return user;
  }

  @Nested
  class ReadOperations {

    @Test
    void shouldMapAllLinksToDtos() {
      UUID superiorId = UUID.randomUUID();
      UUID subordinateId = UUID.randomUUID();
      when(hierarchyLinkRepository.findAllWithUsers())
          .thenReturn(List.of(link(superiorId, subordinateId)));

      var result = service.getAllLinks();

      assertThat(result)
          .singleElement()
          .satisfies(dto -> {
            assertThat(dto.getSuperiorId()).isEqualTo(superiorId);
            assertThat(dto.getSubordinateId()).isEqualTo(subordinateId);
          });
    }

    @Test
    void shouldMapSubordinatesToDtos() {
      UUID superiorId = UUID.randomUUID();
      UUID subordinateId = UUID.randomUUID();
      when(hierarchyLinkRepository.findSubordinatesOf(superiorId))
          .thenReturn(List.of(link(superiorId, subordinateId)));

      List<HierarchyLinkDto> result = service.getSubordinatesOf(superiorId);

      assertThat(result)
          .singleElement()
          .satisfies(dto -> assertThat(dto.getSubordinateId()).isEqualTo(subordinateId));
    }

    @Test
    void shouldMapSuperiorsToDtos() {
      UUID superiorId = UUID.randomUUID();
      UUID subordinateId = UUID.randomUUID();
      when(hierarchyLinkRepository.findSuperiorsOf(subordinateId))
          .thenReturn(List.of(link(superiorId, subordinateId)));

      List<HierarchyLinkDto> result = service.getSuperiorsOf(subordinateId);

      assertThat(result)
          .singleElement()
          .satisfies(dto -> assertThat(dto.getSuperiorId()).isEqualTo(superiorId));
    }
  }

  @Nested
  class CreateLink {

    @Test
    void shouldRejectSelfReference() {
      UUID userId = UUID.randomUUID();
      CreateHierarchyLinkRequest request = request(userId, userId);

      assertThatThrownBy(() -> service.createLink(request, UUID.randomUUID(), "127.0.0.1"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Un usuario no puede ser su propio superior");
    }

    @Test
    void shouldRejectDuplicateLink() {
      UUID superiorId = UUID.randomUUID();
      UUID subordinateId = UUID.randomUUID();
      CreateHierarchyLinkRequest request = request(superiorId, subordinateId);
      when(hierarchyLinkRepository.existsBySuperiorIdAndSubordinateId(superiorId, subordinateId))
          .thenReturn(true);

      assertThatThrownBy(() -> service.createLink(request, UUID.randomUUID(), "127.0.0.1"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Esta relación jerárquica ya existe");
    }

    @Test
    void shouldThrowWhenSuperiorCannotBeLoaded() {
      UUID superiorId = UUID.randomUUID();
      UUID subordinateId = UUID.randomUUID();
      UUID adminId = UUID.randomUUID();
      when(hierarchyLinkRepository.existsBySuperiorIdAndSubordinateId(superiorId, subordinateId))
          .thenReturn(false);
      when(userRepository.findById(superiorId)).thenReturn(Optional.empty());

      assertThatThrownBy(
              () -> service.createLink(request(superiorId, subordinateId), adminId, "127.0.0.1"))
          .isInstanceOf(EntityNotFoundException.class)
          .hasMessage("Superior no encontrado");
    }

    @Test
    void shouldCreateLinkSaveHistoryAndAuditIt() {
      UUID superiorId = UUID.randomUUID();
      UUID subordinateId = UUID.randomUUID();
      UUID adminId = UUID.randomUUID();
      User superior = user(superiorId, "SUP-1");
      User subordinate = user(subordinateId, "SUB-1");
      User admin = user(adminId, "ADM-1");
      when(hierarchyLinkRepository.existsBySuperiorIdAndSubordinateId(superiorId, subordinateId))
          .thenReturn(false);
      when(userRepository.findById(superiorId)).thenReturn(Optional.of(superior));
      when(userRepository.findById(subordinateId)).thenReturn(Optional.of(subordinate));
      when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));
      when(hierarchyLinkRepository.save(any(HierarchyLink.class)))
          .thenAnswer(invocation -> {
            HierarchyLink link = invocation.getArgument(0);
            ReflectionTestUtils.setField(link, "id", UUID.randomUUID());
            return link;
          });

      var result = service.createLink(request(superiorId, subordinateId), adminId, "127.0.0.1");

      assertThat(result.getSuperiorId()).isEqualTo(superiorId);
      assertThat(result.getSubordinateId()).isEqualTo(subordinateId);
      verify(hierarchyHistoryRepository).save(any());
      ArgumentCaptor<AuditLogEntry> captor = ArgumentCaptor.forClass(AuditLogEntry.class);
      verify(auditApplicationService).log(captor.capture());
      AuditLogEntry entry = captor.getValue();
      assertThat(entry.eventType()).isEqualTo("HIERARCHY_CHANGE");
      assertThat(entry.userId()).isEqualTo(adminId);
      assertThat(entry.targetType()).isEqualTo("HierarchyLink");
      assertThat(entry.newValue()).isEqualTo("SUP-1 -> SUB-1");
      assertThat(entry.ipAddress()).isEqualTo("127.0.0.1");
      assertThat(entry.description()).isEqualTo("Relación jerárquica creada");
    }
  }

  @Nested
  class DeleteLink {

    @Test
    void shouldThrowWhenLinkCannotBeLoaded() {
      UUID linkId = UUID.randomUUID();
      when(hierarchyLinkRepository.findById(linkId)).thenReturn(Optional.empty());

      assertThatThrownBy(() -> service.deleteLink(linkId, UUID.randomUUID(), "127.0.0.1"))
          .isInstanceOf(EntityNotFoundException.class)
          .hasMessage("Relación jerárquica no encontrada");
    }

    @Test
    void shouldDeleteLinkAndPersistHistory() {
      UUID superiorId = UUID.randomUUID();
      UUID subordinateId = UUID.randomUUID();
      UUID adminId = UUID.randomUUID();
      UUID linkId = UUID.randomUUID();
      HierarchyLink link = link(superiorId, subordinateId);
      ReflectionTestUtils.setField(link, "id", linkId);
      when(hierarchyLinkRepository.findById(linkId)).thenReturn(Optional.of(link));
      when(userRepository.findById(adminId)).thenReturn(Optional.of(user(adminId, "ADM-1")));

      service.deleteLink(linkId, adminId, "127.0.0.1");

      ArgumentCaptor<com.imputar.identity.domain.model.HierarchyHistory> historyCaptor =
          ArgumentCaptor.forClass(com.imputar.identity.domain.model.HierarchyHistory.class);
      verify(hierarchyHistoryRepository).save(historyCaptor.capture());
      assertThat(historyCaptor.getValue().getAction()).isEqualTo("DELETED");
      verify(hierarchyLinkRepository).delete(link);
      verify(auditApplicationService)
          .log(
              AuditLogEntry.builder()
                  .eventType("HIERARCHY_CHANGE")
                  .userId(adminId)
                  .targetId(linkId.toString())
                  .targetType("HierarchyLink")
                  .oldValue("SUP-" + superiorId + " -> SUB-" + subordinateId)
                  .ipAddress("127.0.0.1")
                  .description("Relación jerárquica eliminada")
                  .build());
    }
  }
}
