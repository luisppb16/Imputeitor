/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

export type SystemRole = 'ADMIN' | 'USER';

export type ApiResponse<T> = {
    success: boolean;
    message?: string;
    data: T;
};

export type PageResponse<T> = {
    content: T[];
    totalElements: number;
    totalPages: number;
    number: number;
    size: number;
};

export type UserDto = {
    id: string;
    employeeNumber: string;
    email: string;
    firstName?: string;
    lastName?: string;
    fullName: string;
    systemRole: SystemRole;
    firstLogin: boolean;
    active: boolean;
};

export type UserStatsDto = {
    activeNow: number;
    totalRegistered: number;
    windowMinutes: number;
};

export type ReportFormat = 'xlsx' | 'pdf';

export type LoginResponse = {
    token: string;
    user: UserDto;
    firstLogin: boolean;
};

export type ProjectDto = {
    id: string;
    code: string;
    name: string;
    description?: string;
    active: boolean;
    weeklyTargetHoursOverride?: number;
};

export type EntryLine = {
    projectId: string;
    entryDate: string;
    endDate?: string;
    hours: number;
    notes?: string;
};

export type ValidationWarning = {
    type: string;
    date: string;
    totalHours: number;
    limitHours: number;
    message: string;
};

export type TimeEntryDto = {
    id: string;
    userId: string;
    projectId: string;
    entryDate: string;
    endDate?: string;
    hours: number;
    notes?: string;
};

export type SaveEntriesResponse = {
    saved: TimeEntryDto[];
    warnings: ValidationWarning[];
};

export type WeeklyTargetConfigDto = {
    id: string;
    targetHours: number;
    dailyMaxHours: number;
    warnOnExceed: boolean;
};

export type HierarchyLinkDto = {
    id: string;
    superiorId: string;
    superiorName: string;
    superiorEmployeeNumber: string;
    subordinateId: string;
    subordinateName: string;
    subordinateEmployeeNumber: string;
    createdAt: string;
};

export type AuditConfig = {
    id: string;
    eventType: string;
    enabled: boolean;
    displayName: string;
    updatedAt: string;
};

export type AuditEvent = {
    id: string;
    eventType: string;
    userId?: string;
    employeeNumber?: string;
    targetId?: string;
    targetType?: string;
    oldValue?: string;
    newValue?: string;
    ipAddress?: string;
    description?: string;
    createdAt: string;
};

