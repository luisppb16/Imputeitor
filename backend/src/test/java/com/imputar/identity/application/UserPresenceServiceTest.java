/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import com.imputar.identity.domain.repository.UserRepository;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserPresenceServiceTest {

  @Mock private UserRepository userRepository;

  @InjectMocks private UserPresenceService service;

  @Test
  void shouldTouchUserPresenceWithOneMinuteWindow() {
    UUID userId = UUID.randomUUID();
    ArgumentCaptor<OffsetDateTime> nowCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
    ArgumentCaptor<OffsetDateTime> staleCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);

    service.markSeen(userId);

    verify(userRepository).touchLastSeenAt(eq(userId), nowCaptor.capture(), staleCaptor.capture());
    assertThat(staleCaptor.getValue()).isEqualTo(nowCaptor.getValue().minusSeconds(60));
  }
}
