/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.imputar.identity.application.dto.BulkImportResult;
import com.imputar.identity.application.dto.CreateUserRequest;
import com.imputar.identity.application.dto.UpdateUserRequest;
import com.imputar.identity.domain.model.SystemRole;
import com.imputar.identity.domain.model.User;
import com.imputar.identity.domain.repository.UserRepository;
import com.imputar.notification.application.EmailApplicationService;
import com.imputar.reporting.application.AuditApplicationService;
import com.imputar.reporting.application.AuditLogEntry;
import jakarta.persistence.EntityNotFoundException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class UserApplicationServiceTest {

  @Mock private UserRepository userRepository;

  @Mock private PasswordEncoder passwordEncoder;

  @Mock private EmailApplicationService emailApplicationService;

  @Mock private AuditApplicationService auditApplicationService;

  @Mock private AccountActivationService accountActivationService;

  @InjectMocks private UserApplicationService service;

  private CreateUserRequest createUserRequest() {
    CreateUserRequest request = new CreateUserRequest();
    request.setEmployeeNumber("000001");
    request.setEmail("user@example.com");
    request.setFirstName("Ana");
    request.setLastName("López");
    request.setSystemRole("ADMIN");
    return request;
  }

  private InputStream inputStream(String content) {
    return new java.io.ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
  }

  private User user(String employeeNumber, SystemRole role, boolean active) {
    User user =
        new User(
            employeeNumber,
            employeeNumber.toLowerCase() + "@example.com",
            "hash",
            "Ana",
            "López",
            role);
    user.setActive(active);
    return user;
  }

  @Nested
  class ListUsers {

    @Test
    void shouldMapPagedUsersToDtos() {
      User user = user("000001", SystemRole.ADMIN, true);
      when(userRepository.findAll(PageRequest.of(0, 10))).thenReturn(new PageImpl<>(List.of(user)));

      var result = service.listUsers(PageRequest.of(0, 10));

      assertThat(result.getContent())
          .singleElement()
          .satisfies(dto -> {
            assertThat(dto.getEmployeeNumber()).isEqualTo("000001");
            assertThat(dto.getSystemRole()).isEqualTo("ADMIN");
          });
    }
  }

  @Nested
  class ListAllActiveUsers {

    @Test
    void shouldReturnOnlyActiveUsers() {
      when(userRepository.findByActiveTrue())
          .thenReturn(List.of(user("000001", SystemRole.USER, true)));

      var result = service.listAllActiveUsers();

      assertThat(result).extracting(dto -> dto.getEmployeeNumber()).containsExactly("000001");
    }
  }

  @Nested
  class GetUserStats {

    @Test
    void shouldClampWindowMinutesToAtLeastOneMinute() {
      when(userRepository.countByActiveTrueAndLastSeenAtAfter(any(OffsetDateTime.class)))
          .thenReturn(3L);
      when(userRepository.count()).thenReturn(12L);

      var result = service.getUserStats(0);

      assertThat(result.getWindowMinutes()).isEqualTo(1);
      assertThat(result.getActiveNow()).isEqualTo(3L);
      assertThat(result.getTotalRegistered()).isEqualTo(12L);
    }
  }

  @Nested
  class CreateUser {

    @Test
    void shouldThrowWhenEmployeeNumberAlreadyExists() {
      CreateUserRequest request = createUserRequest();
      when(userRepository.existsByEmployeeNumber("000001")).thenReturn(true);

      assertThatThrownBy(() -> service.createUser(request, UUID.randomUUID(), "127.0.0.1"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Ya existe un usuario con el número de empleado: 000001");

      verify(userRepository, never()).existsByEmail(any());
      verifyNoInteractions(passwordEncoder, emailApplicationService, auditApplicationService);
    }

    @Test
    void shouldThrowWhenEmailAlreadyExists() {
      CreateUserRequest request = createUserRequest();
      when(userRepository.existsByEmployeeNumber("000001")).thenReturn(false);
      when(userRepository.existsByEmail("user@example.com")).thenReturn(true);

      assertThatThrownBy(() -> service.createUser(request, UUID.randomUUID(), "127.0.0.1"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("Ya existe un usuario con el email: user@example.com");

      verifyNoInteractions(passwordEncoder, emailApplicationService, auditApplicationService);
    }

    @Test
    void shouldCreateUserAndSendWelcomeEmail() {
      UUID createdBy = UUID.randomUUID();
      CreateUserRequest request = createUserRequest();
      when(userRepository.existsByEmployeeNumber("000001")).thenReturn(false);
      when(userRepository.existsByEmail("user@example.com")).thenReturn(false);
      when(passwordEncoder.encode("000001")).thenReturn("encoded-password");
      when(userRepository.save(any(User.class)))
          .thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            return saved;
          });

      var result = service.createUser(request, createdBy, "127.0.0.1");

      assertThat(result.getEmployeeNumber()).isEqualTo("000001");
      assertThat(result.getEmail()).isEqualTo("user@example.com");
      assertThat(result.getSystemRole()).isEqualTo("ADMIN");
      verify(emailApplicationService)
          .sendWelcomeEmail(eq("user@example.com"), eq("Ana López"), eq("000001"));
      ArgumentCaptor<AuditLogEntry> captor = ArgumentCaptor.forClass(AuditLogEntry.class);
      verify(auditApplicationService).log(captor.capture());
      AuditLogEntry entry = captor.getValue();
      assertThat(entry.eventType()).isEqualTo("CREATE_USER");
      assertThat(entry.userId()).isEqualTo(createdBy);
      assertThat(entry.targetType()).isEqualTo("User");
      assertThat(entry.newValue()).isEqualTo("000001");
      assertThat(entry.ipAddress()).isEqualTo("127.0.0.1");
      assertThat(entry.description()).isEqualTo("Usuario creado");
    }

    @Test
    void shouldRejectInvalidEmployeeNumbers() {
      CreateUserRequest request = createUserRequest();
      request.setEmployeeNumber("ABC123");

      assertThatThrownBy(() -> service.createUser(request, UUID.randomUUID(), "127.0.0.1"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("6 digitos");
    }

    @Test
    void shouldDefaultNullRoleToUser() {
      UUID createdBy = UUID.randomUUID();
      CreateUserRequest request = createUserRequest();
      request.setSystemRole(null);
      when(userRepository.existsByEmployeeNumber("000001")).thenReturn(false);
      when(userRepository.existsByEmail("user@example.com")).thenReturn(false);
      when(passwordEncoder.encode("000001")).thenReturn("encoded-password");
      when(userRepository.save(any(User.class)))
          .thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            return saved;
          });

      var result = service.createUser(request, createdBy, "127.0.0.1");

      assertThat(result.getSystemRole()).isEqualTo("USER");
    }
  }

  @Nested
  class UpdateUser {

    @Test
    void shouldThrowWhenUserDoesNotExist() {
      UUID userId = UUID.randomUUID();
      when(userRepository.findById(userId)).thenReturn(Optional.empty());

      assertThatThrownBy(() ->
              service.updateUser(userId, new UpdateUserRequest(), UUID.randomUUID(), "127.0.0.1"))
          .isInstanceOf(EntityNotFoundException.class)
          .hasMessage("Usuario no encontrado: " + userId);
    }

    @Test
    void shouldUpdateOnlyProvidedFieldsAndFallbackToUserRoleWhenRoleIsInvalid() {
      UUID userId = UUID.randomUUID();
      User user = user("000001", SystemRole.ADMIN, true);
      ReflectionTestUtils.setField(user, "id", userId);
      UpdateUserRequest request = new UpdateUserRequest();
      request.setEmail("updated@example.com");
      request.setFirstName("María");
      request.setSystemRole("invalid-role");
      request.setActive(false);
      when(userRepository.findById(userId)).thenReturn(Optional.of(user));
      when(userRepository.save(user)).thenReturn(user);

      var result = service.updateUser(userId, request, UUID.randomUUID(), "127.0.0.1");

      assertThat(result.getEmail()).isEqualTo("updated@example.com");
      assertThat(result.getFirstName()).isEqualTo("María");
      assertThat(result.getSystemRole()).isEqualTo("USER");
      assertThat(result.isActive()).isFalse();
      ArgumentCaptor<AuditLogEntry> captor = ArgumentCaptor.forClass(AuditLogEntry.class);
      verify(auditApplicationService).log(captor.capture());
      AuditLogEntry entry = captor.getValue();
      assertThat(entry.eventType()).isEqualTo("UPDATE_USER");
      assertThat(entry.targetId()).isEqualTo(userId.toString());
      assertThat(entry.targetType()).isEqualTo("User");
      assertThat(entry.oldValue()).isEqualTo("000001/ADMIN/000001@example.com");
      assertThat(entry.newValue()).isEqualTo("USER/updated@example.com");
      assertThat(entry.ipAddress()).isEqualTo("127.0.0.1");
      assertThat(entry.description()).isEqualTo("Usuario actualizado");
    }

    @Test
    void shouldNotUpdateFieldsWhenNullProvided() {
      UUID userId = UUID.randomUUID();
      User user = user("000001", SystemRole.ADMIN, true);
      ReflectionTestUtils.setField(user, "id", userId);
      UpdateUserRequest request = new UpdateUserRequest();
      // all fields null
      when(userRepository.findById(userId)).thenReturn(Optional.of(user));
      when(userRepository.save(user)).thenReturn(user);

      var result = service.updateUser(userId, request, UUID.randomUUID(), "127.0.0.1");

      assertThat(result.getEmail()).isEqualTo("000001@example.com");
      assertThat(result.getFirstName()).isEqualTo("Ana");
      assertThat(result.getLastName()).isEqualTo("López");
      assertThat(result.getSystemRole()).isEqualTo("ADMIN");
      assertThat(result.isActive()).isTrue();
      verify(accountActivationService, never()).issueToken(any(), any());
    }

    @Test
    void shouldRejectBlankEmail() {
      UUID userId = UUID.randomUUID();
      User user = user("000001", SystemRole.ADMIN, true);
      ReflectionTestUtils.setField(user, "id", userId);
      UpdateUserRequest request = new UpdateUserRequest();
      request.setEmail("   ");
      when(userRepository.findById(userId)).thenReturn(Optional.of(user));

      assertThatThrownBy(() -> service.updateUser(userId, request, UUID.randomUUID(), "127.0.0.1"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("El email no puede estar vacio");
    }

    @Test
    void shouldReissueActivationWhenEmailChangesForPendingUser() {
      UUID userId = UUID.randomUUID();
      User user = user("000001", SystemRole.ADMIN, true);
      ReflectionTestUtils.setField(user, "id", userId);
      UpdateUserRequest request = new UpdateUserRequest();
      request.setEmail("nuevo@example.com");
      when(userRepository.findById(userId)).thenReturn(Optional.of(user));
      when(userRepository.save(user)).thenReturn(user);

      service.updateUser(userId, request, UUID.randomUUID(), "127.0.0.1");

      assertThat(user.getEmail()).isEqualTo("nuevo@example.com");
      verify(accountActivationService).issueToken(user, "127.0.0.1");
    }

    @Test
    void shouldNotReissueActivationForActiveUserWhenEmailChanges() {
      UUID userId = UUID.randomUUID();
      User user = user("000001", SystemRole.ADMIN, true);
      user.completeActivation("hash");
      ReflectionTestUtils.setField(user, "id", userId);
      UpdateUserRequest request = new UpdateUserRequest();
      request.setEmail("nuevo@example.com");
      when(userRepository.findById(userId)).thenReturn(Optional.of(user));
      when(userRepository.save(user)).thenReturn(user);

      service.updateUser(userId, request, UUID.randomUUID(), "127.0.0.1");

      verify(accountActivationService, never()).issueToken(any(), any());
    }

    @Test
    void shouldRejectEmailsAlreadyInUse() {
      UUID userId = UUID.randomUUID();
      User user = user("000001", SystemRole.ADMIN, true);
      ReflectionTestUtils.setField(user, "id", userId);
      UpdateUserRequest request = new UpdateUserRequest();
      request.setEmail("used@example.com");
      when(userRepository.findById(userId)).thenReturn(Optional.of(user));
      when(userRepository.existsByEmail("used@example.com")).thenReturn(true);

      assertThatThrownBy(() -> service.updateUser(userId, request, UUID.randomUUID(), "127.0.0.1"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("El email ya está en uso");
    }
  }

  @Nested
  class ResetUserPassword {

    @Test
    void shouldResetPasswordAndMarkFirstLogin() {
      UUID userId = UUID.randomUUID();
      User user = user("000001", SystemRole.USER, true);
      when(userRepository.findById(userId)).thenReturn(Optional.of(user));
      when(passwordEncoder.encode("000001")).thenReturn("reset-hash");

      service.resetUserPassword(userId, UUID.randomUUID(), "127.0.0.1");

      assertThat(user.getPasswordHash()).isEqualTo("reset-hash");
      assertThat(user.isFirstLogin()).isTrue();
      verify(userRepository).save(user);
      ArgumentCaptor<AuditLogEntry> captor = ArgumentCaptor.forClass(AuditLogEntry.class);
      verify(auditApplicationService).log(captor.capture());
      AuditLogEntry entry = captor.getValue();
      assertThat(entry.eventType()).isEqualTo("PASSWORD_CHANGE");
      assertThat(entry.targetId()).isEqualTo(userId.toString());
      assertThat(entry.targetType()).isEqualTo("User");
      assertThat(entry.newValue()).isEqualTo("RESET_BY_ADMIN");
      assertThat(entry.ipAddress()).isEqualTo("127.0.0.1");
      assertThat(entry.description()).isEqualTo("Contraseña reseteada por admin");
    }
  }

  @Nested
  class BulkImportUsers {

    @Test
    void shouldCreateUpdateAndTrackFailuresDuringImport() {
      UUID importedBy = UUID.randomUUID();
      User existing = user("000001", SystemRole.USER, true);
      when(userRepository.findByEmployeeNumber("000001")).thenReturn(Optional.of(existing));
      when(userRepository.findByEmployeeNumber("000002")).thenReturn(Optional.empty());
      when(passwordEncoder.encode("000002")).thenReturn("hash-2");
      when(userRepository.save(any(User.class)))
          .thenAnswer(invocation -> invocation.getArgument(0));

      String csv =
          String.join(
              "\n",
              "employeeNumber,email,firstName,lastName,role",
              "000001,updated@example.com,Ana,López,ADMIN",
              "000002,new@example.com,Carlos,Pérez,invalid-role",
              "BROKEN");

      BulkImportResult result = service.bulkImportUsers(inputStream(csv), importedBy, "127.0.0.1");

      assertThat(result.getUpdated()).isEqualTo(1);
      assertThat(result.getCreated()).isEqualTo(1);
      assertThat(result.getFailed()).isEqualTo(1);
      assertThat(result.getErrors())
          .singleElement()
          .satisfies(error -> assertThat(error).contains("Fila 4: Formato inválido"));
      assertThat(existing.getEmail()).isEqualTo("updated@example.com");
      verify(auditApplicationService)
          .log(
              AuditLogEntry.builder()
                  .eventType("IMPORT_USERS_CSV")
                  .userId(importedBy)
                  .newValue("creados=1,actualizados=1,fallidos=1")
                  .ipAddress("127.0.0.1")
                  .description("Importación masiva de usuarios CSV")
                  .build());
    }

    @Test
    void shouldSkipLinesWithInsufficientColumns() {
      UUID importedBy = UUID.randomUUID();
      String csv = String.join("\n", "employeeNumber,email,firstName,lastName,role", "SHORT");

      var result = service.bulkImportUsers(inputStream(csv), importedBy, "127.0.0.1");

      assertThat(result.getFailed()).isEqualTo(1);
      assertThat(result.getErrors())
          .singleElement()
          .satisfies(error -> assertThat(error).contains("Fila 2: Formato inválido"));
    }

    @Test
    void shouldUpdateUserIgnoringNullOrBlankColumns() {
      UUID importedBy = UUID.randomUUID();
      User existing = user("000001", SystemRole.ADMIN, true);
      when(userRepository.findByEmployeeNumber("000001")).thenReturn(Optional.of(existing));
      when(userRepository.save(any(User.class)))
          .thenAnswer(invocation -> invocation.getArgument(0));

      // Leave name un-changed
      String csv = String.join("\n", "employeeNumber,email", "000001,new@example.com");

      var result = service.bulkImportUsers(inputStream(csv), importedBy, "127.0.0.1");

      assertThat(result.getUpdated()).isEqualTo(1);
      assertThat(existing.getEmail()).isEqualTo("new@example.com");
      assertThat(existing.getFirstName()).isEqualTo("Ana"); // remains original
      assertThat(existing.getLastName()).isEqualTo("López");
    }

    @Test
    void shouldWrapCsvReadErrors() {
      InputStream nullStream = null;

      assertThatThrownBy(() -> service.bulkImportUsers(nullStream, UUID.randomUUID(), "127.0.0.1"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("Error al leer el CSV");
    }
  }
}
