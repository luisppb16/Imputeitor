package com.imputar.reporting.infrastructure.web;
import com.imputar.reporting.application.AuditApplicationService;
import com.imputar.reporting.domain.model.AuditConfig;
import com.imputar.reporting.domain.model.AuditEvent;
import com.imputar.shared.infrastructure.web.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.OffsetDateTime;
import java.util.*;
@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {
    private final AuditApplicationService auditService;
    @GetMapping("/events")
    public ResponseEntity<ApiResponse<Page<AuditEvent>>> getEvents(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime to,
            Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.ok(auditService.getEvents(from, to, pageable)));
    }
    @GetMapping("/config")
    public ResponseEntity<ApiResponse<List<AuditConfig>>> getConfig() {
        return ResponseEntity.ok(ApiResponse.ok(auditService.getAllConfigs()));
    }
    @PutMapping("/config")
    public ResponseEntity<ApiResponse<List<AuditConfig>>> updateConfig(@RequestBody Map<String, Boolean> updates) {
        return ResponseEntity.ok(ApiResponse.ok(auditService.updateConfigs(updates)));
    }
}
