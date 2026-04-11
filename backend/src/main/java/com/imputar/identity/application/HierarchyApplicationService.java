/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.application;

import com.imputar.identity.application.dto.*;
import com.imputar.identity.domain.model.*;
import com.imputar.identity.domain.repository.*;
import com.imputar.reporting.application.AuditApplicationService;
import com.imputar.reporting.application.AuditLogEntry;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class HierarchyApplicationService {

  private final HierarchyLinkRepository hierarchyLinkRepository;
  private final HierarchyHistoryRepository hierarchyHistoryRepository;
  private final UserRepository userRepository;
  private final AuditApplicationService auditApplicationService;

  public List<HierarchyLinkDto> getAllLinks() {
    return hierarchyLinkRepository.findAllWithUsers().stream().map(this::toDto).toList();
  }

  public List<HierarchyLinkDto> getSubordinatesOf(UUID userId) {
    return hierarchyLinkRepository.findSubordinatesOf(userId).stream().map(this::toDto).toList();
  }

  public List<HierarchyLinkDto> getSuperiorsOf(UUID userId) {
    return hierarchyLinkRepository.findSuperiorsOf(userId).stream().map(this::toDto).toList();
  }

  @Transactional
  public HierarchyLinkDto createLink(
      CreateHierarchyLinkRequest request, UUID adminId, String ipAddress) {
    if (request.getSuperiorId().equals(request.getSubordinateId())) {
      throw new IllegalArgumentException("Un usuario no puede ser su propio superior");
    }
    if (hierarchyLinkRepository.existsBySuperiorIdAndSubordinateId(
        request.getSuperiorId(), request.getSubordinateId())) {
      throw new IllegalArgumentException("Esta relación jerárquica ya existe");
    }

    User superior =
        userRepository
            .findById(request.getSuperiorId())
            .orElseThrow(() -> new EntityNotFoundException("Superior no encontrado"));
    User subordinate =
        userRepository
            .findById(request.getSubordinateId())
            .orElseThrow(() -> new EntityNotFoundException("Subordinado no encontrado"));
    User admin =
        userRepository
            .findById(adminId)
            .orElseThrow(() -> new EntityNotFoundException("Admin no encontrado"));

    HierarchyLink link = new HierarchyLink(superior, subordinate, admin);
    link = hierarchyLinkRepository.save(link);

    hierarchyHistoryRepository.save(
        new HierarchyHistory(superior.getId(), subordinate.getId(), "CREATED", admin));

    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType("HIERARCHY_CHANGE")
            .userId(adminId)
            .targetId(link.getId().toString())
            .targetType("HierarchyLink")
            .newValue(superior.getEmployeeNumber() + " -> " + subordinate.getEmployeeNumber())
            .ipAddress(ipAddress)
            .description("Relación jerárquica creada")
            .build());

    return toDto(link);
  }

  @Transactional
  public void deleteLink(UUID linkId, UUID adminId, String ipAddress) {
    HierarchyLink link =
        hierarchyLinkRepository
            .findById(linkId)
            .orElseThrow(() -> new EntityNotFoundException("Relación jerárquica no encontrada"));

    User admin =
        userRepository
            .findById(adminId)
            .orElseThrow(() -> new EntityNotFoundException("Admin no encontrado"));

    hierarchyHistoryRepository.save(
        new HierarchyHistory(
            link.getSuperior().getId(), link.getSubordinate().getId(), "DELETED", admin));

    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType("HIERARCHY_CHANGE")
            .userId(adminId)
            .targetId(linkId.toString())
            .targetType("HierarchyLink")
            .oldValue(
                link.getSuperior().getEmployeeNumber()
                    + " -> "
                    + link.getSubordinate().getEmployeeNumber())
            .ipAddress(ipAddress)
            .description("Relación jerárquica eliminada")
            .build());

    hierarchyLinkRepository.delete(link);
  }

  private HierarchyLinkDto toDto(HierarchyLink link) {
    return HierarchyLinkDto.builder()
        .id(link.getId())
        .superiorId(link.getSuperior().getId())
        .superiorName(link.getSuperior().getFullName())
        .superiorEmployeeNumber(link.getSuperior().getEmployeeNumber())
        .subordinateId(link.getSubordinate().getId())
        .subordinateName(link.getSubordinate().getFullName())
        .subordinateEmployeeNumber(link.getSubordinate().getEmployeeNumber())
        .createdAt(link.getCreatedAt())
        .build();
  }
}
