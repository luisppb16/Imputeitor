package com.imputar.identity.application;

import com.imputar.identity.domain.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserPresenceService {

    // Evita actualizar en cada request para reducir writes sobre users.
    private static final int TOUCH_EVERY_SECONDS = 60;

    private final UserRepository userRepository;

    @Transactional
    public void markSeen(UUID userId) {
        OffsetDateTime now = OffsetDateTime.now();
        OffsetDateTime staleBefore = now.minusSeconds(TOUCH_EVERY_SECONDS);
        userRepository.touchLastSeenAt(userId, now, staleBefore);
    }
}

