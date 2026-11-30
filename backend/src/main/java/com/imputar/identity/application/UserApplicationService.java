/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.application;

import com.imputar.identity.application.dto.BulkImportResult;
import com.imputar.identity.application.dto.CreateUserRequest;
import com.imputar.identity.application.dto.UpdateUserRequest;
import com.imputar.identity.application.dto.UserDto;
import com.imputar.identity.application.dto.UserStatsDto;
import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import com.imputar.identity.domain.repository.UserRepository;
import com.imputar.notification.application.EmailApplicationService;
import com.imputar.reporting.application.AuditApplicationService;
import com.imputar.reporting.application.AuditLogEntry;
import com.opencsv.CSVReader;
import com.opencsv.exceptions.CsvValidationException;
import jakarta.persistence.EntityNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserApplicationService {

  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;
  private final EmailApplicationService emailApplicationService;
  private final AuditApplicationService auditApplicationService;
  private final AccountActivationService accountActivationService;

  public Page<UserDto> listUsers(Pageable pageable) {
    return userRepository.findAll(pageable).map(AuthApplicationService::toDto);
  }

  public List<UserDto> listAllActiveUsers() {
    return userRepository.findByActiveTrue().stream().map(AuthApplicationService::toDto).toList();
  }

  public UserStatsDto getUserStats(int windowMinutes) {
    int safeWindow = Math.max(1, windowMinutes);
    OffsetDateTime since = OffsetDateTime.now().minusMinutes(safeWindow);
    long activeNow = userRepository.countByActiveTrueAndLastSeenAtAfter(since);
    long totalRegistered = userRepository.count();

    return UserStatsDto.builder()
        .activeNow(activeNow)
        .totalRegistered(totalRegistered)
        .windowMinutes(safeWindow)
        .build();
  }

  @Transactional
  public UserDto createUser(CreateUserRequest request, UUID createdBy, String ipAddress) {
    requireValidEmployeeNumber(request.getEmployeeNumber());
    if (userRepository.existsByEmployeeNumber(request.getEmployeeNumber())) {
      throw new IllegalArgumentException(
          "Ya existe un usuario con el número de empleado: " + request.getEmployeeNumber());
    }
    if (userRepository.existsByEmail(request.getEmail())) {
      throw new IllegalArgumentException(
          "Ya existe un usuario con el email: " + request.getEmail());
    }

    SystemRole role = parseRole(request.getSystemRole());
    String initialPassword = passwordEncoder.encode(request.getEmployeeNumber());
    User user =
        new User(
            request.getEmployeeNumber(),
            request.getEmail(),
            initialPassword,
            request.getFirstName(),
            request.getLastName(),
            role);
    user = userRepository.save(user);

    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType("CREATE_USER")
            .userId(createdBy)
            .targetId(user.getId().toString())
            .targetType("User")
            .newValue(request.getEmployeeNumber())
            .ipAddress(ipAddress)
            .description("Usuario creado")
            .build());

    emailApplicationService.sendWelcomeEmail(
        user.getEmail(), user.getFullName(), user.getEmployeeNumber());
    return AuthApplicationService.toDto(user);
  }

  @Transactional
  public UserDto updateUser(
      UUID userId, UpdateUserRequest request, UUID updatedBy, String ipAddress) {
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado: " + userId));

    String oldEmail = user.getEmail();
    String oldRole = user.getSystemRole().name();

    if (request.getEmail() != null) {
      String newEmail = request.getEmail().trim();
      if (newEmail.isEmpty()) {
        throw new IllegalArgumentException("El email no puede estar vacio");
      }
      if (!newEmail.equals(user.getEmail())) {
        if (userRepository.existsByEmail(newEmail)) {
          throw new IllegalArgumentException("El email ya está en uso");
        }
        user.setEmail(newEmail);
      }
    }
    if (request.getFirstName() != null) user.setFirstName(request.getFirstName());
    if (request.getLastName() != null) user.setLastName(request.getLastName());
    if (request.getSystemRole() != null) user.setSystemRole(parseRole(request.getSystemRole()));
    if (request.getActive() != null) user.setActive(request.getActive());

    user = userRepository.save(user);

    if (!user.getEmail().equals(oldEmail) && user.isFirstLogin()) {
      accountActivationService.issueToken(user, ipAddress);
    }

    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType("UPDATE_USER")
            .userId(updatedBy)
            .targetId(userId.toString())
            .targetType("User")
            .oldValue(user.getEmployeeNumber() + "/" + oldRole + "/" + oldEmail)
            .newValue(user.getSystemRole() + "/" + user.getEmail())
            .ipAddress(ipAddress)
            .description("Usuario actualizado")
            .build());

    return AuthApplicationService.toDto(user);
  }

  @Transactional
  public void resetUserPassword(UUID userId, UUID adminId, String ipAddress) {
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado"));
    user.changePassword(passwordEncoder.encode(user.getEmployeeNumber()));
    user.setFirstLogin(true);
    userRepository.save(user);
    accountActivationService.discardTokens(userId);
    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType("PASSWORD_CHANGE")
            .userId(adminId)
            .targetId(userId.toString())
            .targetType("User")
            .newValue("RESET_BY_ADMIN")
            .ipAddress(ipAddress)
            .description("Contraseña reseteada por admin")
            .build());
  }

  @Transactional
  public BulkImportResult bulkImportUsers(
      InputStream csvStream, UUID importedBy, String ipAddress) {
    List<String> errors = new ArrayList<>();
    BulkImportResult result = processCsvStream(csvStream, errors);

    auditApplicationService.log(
        AuditLogEntry.builder()
            .eventType("IMPORT_USERS_CSV")
            .userId(importedBy)
            .newValue(
                "creados="
                    + result.getCreated()
                    + ",actualizados="
                    + result.getUpdated()
                    + ",fallidos="
                    + result.getFailed())
            .ipAddress(ipAddress)
            .description("Importación masiva de usuarios CSV")
            .build());

    return result;
  }

  private BulkImportResult processCsvStream(InputStream csvStream, List<String> errors) {
    ImportCounters counters = new ImportCounters();

    try (CSVReader reader = new CSVReader(new InputStreamReader(csvStream))) {
      reader.readNext(); // skip header
      String[] line;
      int row = 1;
      while ((line = reader.readNext()) != null) {
        row++;
        processCsvLine(line, row, errors, counters);
      }
    } catch (IOException | CsvValidationException | RuntimeException e) {
      throw new IllegalArgumentException("Error al leer el CSV: " + e.getMessage(), e);
    }

    return BulkImportResult.builder()
        .created(counters.created)
        .updated(counters.updated)
        .failed(counters.failed)
        .errors(errors)
        .build();
  }

  private void processCsvLine(
      String[] line, int row, List<String> errors, ImportCounters counters) {
    try {
      if (line.length < 2) {
        throw new IllegalArgumentException(
            "Formato inválido: se requieren al menos número de empleado y email");
      }
      String empNum = line[0].trim();
      requireValidEmployeeNumber(empNum);
      String email = line[1].trim();
      String firstName = line.length > 2 ? line[2].trim() : null;
      String lastName = line.length > 3 ? line[3].trim() : null;
      String roleStr = line.length > 4 ? line[4].trim() : "USER";

      Optional<User> existing = userRepository.findByEmployeeNumber(empNum);
      if (existing.isPresent()) {
        User u = existing.get();
        u.setEmail(email);
        if (firstName != null) u.setFirstName(firstName);
        if (lastName != null) u.setLastName(lastName);
        userRepository.save(u);
        counters.updated++;
      } else {
        SystemRole role = parseRole(roleStr);
        User u = new User(empNum, email, passwordEncoder.encode(empNum), firstName, lastName, role);
        userRepository.save(u);
        counters.created++;
      }
    } catch (RuntimeException e) {
      errors.add("Fila " + row + ": " + e.getMessage());
      counters.failed++;
    }
  }

  private void requireValidEmployeeNumber(String employeeNumber) {
    if (employeeNumber == null || !employeeNumber.matches("^\\d{6}$")) {
      throw new IllegalArgumentException(
          "El numero de empleado debe tener exactamente 6 digitos: " + employeeNumber);
    }
  }

  private SystemRole parseRole(String role) {
    if (role == null || role.isBlank()) return SystemRole.USER;
    try {
      return SystemRole.valueOf(role.toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      return SystemRole.USER;
    }
  }

  private static class ImportCounters {
    int created = 0;
    int updated = 0;
    int failed = 0;
  }
}
