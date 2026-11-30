/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

import type {ProjectDto, TimeEntryStatus, UserDto} from './types';

export const TIME_ENTRY_STATUS_LABELS: Record<TimeEntryStatus, string> = {
    PENDING: 'Pendiente',
    APPROVED: 'Aprobada',
    REJECTED: 'Rechazada',
    CLOSED: 'Cerrada',
};

export const errorMessage = (error: unknown, fallback: string) =>
    error instanceof Error ? error.message : fallback;

export const validateNewPassword = (
    newPassword: string,
    confirmation: string,
): string | null => {
    if (newPassword.length < 8) {
        return 'La contraseña debe tener al menos 8 caracteres';
    }
    if (newPassword !== confirmation) {
        return 'Las contraseñas no coinciden';
    }
    return null;
};

export const userLabel = (user: UserDto) => `${user.employeeNumber} · ${user.fullName}`;

export const projectLabel = (project: ProjectDto) => `${project.name} (${project.code})`;

export const buildUserLabels = (users: UserDto[]) =>
    new Map(users.map((user) => [user.id, userLabel(user)]));

export const buildProjectLabels = (projects: ProjectDto[]) =>
    new Map(projects.map((project) => [project.id, projectLabel(project)]));
