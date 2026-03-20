-- ============================================================
-- V1: Esquema inicial de la base de datos
-- ============================================================
CREATE EXTENSION IF NOT EXISTS "pgcrypto";
-- ============================================================
-- USUARIOS
-- ============================================================
CREATE TABLE users
(
    id              UUID PRIMARY KEY                  DEFAULT gen_random_uuid(),
    employee_number VARCHAR(50) UNIQUE       NOT NULL,
    email           VARCHAR(255) UNIQUE      NOT NULL,
    password_hash   VARCHAR(255)             NOT NULL,
    first_name      VARCHAR(100),
    last_name       VARCHAR(100),
    system_role     VARCHAR(20)              NOT NULL DEFAULT 'USER',
    first_login     BOOLEAN                  NOT NULL DEFAULT true,
    active          BOOLEAN                  NOT NULL DEFAULT true,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
-- ============================================================
-- TOKENS DE RESET DE CONTRASENA
-- ============================================================
CREATE TABLE password_reset_tokens
(
    id         UUID PRIMARY KEY                  DEFAULT gen_random_uuid(),
    user_id    UUID                     NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token      VARCHAR(255) UNIQUE      NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    used       BOOLEAN                  NOT NULL DEFAULT false,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
-- ============================================================
-- JERARQUIA N-N
-- ============================================================
CREATE TABLE hierarchy_links
(
    id             UUID PRIMARY KEY                  DEFAULT gen_random_uuid(),
    superior_id    UUID                     NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    subordinate_id UUID                     NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_by     UUID REFERENCES users (id),
    CONSTRAINT uq_hierarchy_link UNIQUE (superior_id, subordinate_id),
    CONSTRAINT chk_no_self_hierarchy CHECK (superior_id != subordinate_id)
);
CREATE INDEX idx_hierarchy_superior ON hierarchy_links (superior_id);
CREATE INDEX idx_hierarchy_subordinate ON hierarchy_links (subordinate_id);
-- ============================================================
-- HISTORIAL DE JERARQUIA
-- ============================================================
CREATE TABLE hierarchy_history
(
    id             UUID PRIMARY KEY                  DEFAULT gen_random_uuid(),
    superior_id    UUID                     NOT NULL,
    subordinate_id UUID                     NOT NULL,
    action         VARCHAR(20)              NOT NULL,
    valid_from     TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    valid_to       TIMESTAMP WITH TIME ZONE,
    changed_by     UUID REFERENCES users (id)
);
CREATE INDEX idx_hierarchy_history_superior ON hierarchy_history (superior_id);
CREATE INDEX idx_hierarchy_history_subordinate ON hierarchy_history (subordinate_id);
-- ============================================================
-- PROYECTOS
-- ============================================================
CREATE TABLE projects
(
    id                           UUID PRIMARY KEY                  DEFAULT gen_random_uuid(),
    code                         VARCHAR(100) UNIQUE      NOT NULL,
    name                         VARCHAR(255)             NOT NULL,
    description                  TEXT,
    active                       BOOLEAN                  NOT NULL DEFAULT true,
    weekly_target_hours_override DECIMAL(5, 2),
    created_at                   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at                   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
-- ============================================================
-- CONFIGURACION GLOBAL DE HORAS SEMANALES
-- ============================================================
CREATE TABLE weekly_target_config
(
    id              UUID PRIMARY KEY                  DEFAULT gen_random_uuid(),
    target_hours    DECIMAL(5, 2)            NOT NULL DEFAULT 40.0,
    daily_max_hours DECIMAL(5, 2)            NOT NULL DEFAULT 10.0,
    warn_on_exceed  BOOLEAN                  NOT NULL DEFAULT true,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_by      UUID REFERENCES users (id)
);
INSERT INTO weekly_target_config (target_hours, daily_max_hours, warn_on_exceed)
VALUES (40.0, 10.0, true);
-- ============================================================
-- IMPUTACIONES DE HORAS
-- ============================================================
CREATE TABLE time_entries
(
    id               UUID PRIMARY KEY                  DEFAULT gen_random_uuid(),
    user_id          UUID                     NOT NULL REFERENCES users (id),
    project_id       UUID                     NOT NULL REFERENCES projects (id),
    entry_date       DATE                     NOT NULL,
    hours            DECIMAL(5, 2)            NOT NULL,
    notes            TEXT,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    last_modified_by UUID REFERENCES users (id)
);
CREATE INDEX idx_time_entries_user ON time_entries (user_id);
CREATE INDEX idx_time_entries_project ON time_entries (project_id);
CREATE INDEX idx_time_entries_date ON time_entries (entry_date);
CREATE INDEX idx_time_entries_user_date ON time_entries (user_id, entry_date);
-- ============================================================
-- AUDITORIA
-- ============================================================
CREATE TABLE audit_events
(
    id              UUID PRIMARY KEY                  DEFAULT gen_random_uuid(),
    event_type      VARCHAR(100)             NOT NULL,
    user_id         UUID REFERENCES users (id),
    employee_number VARCHAR(50),
    target_id       VARCHAR(255),
    target_type     VARCHAR(100),
    old_value       TEXT,
    new_value       TEXT,
    ip_address      VARCHAR(45),
    description     TEXT,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_audit_events_type ON audit_events (event_type);
CREATE INDEX idx_audit_events_user ON audit_events (user_id);
CREATE INDEX idx_audit_events_created_at ON audit_events (created_at);
/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

-- ============================================================
-- CONFIGURACION DE AUDITORIA
-- ============================================================
CREATE TABLE audit_config
(
    id           UUID PRIMARY KEY                  DEFAULT gen_random_uuid(),
    event_type   VARCHAR(100) UNIQUE      NOT NULL,
    enabled      BOOLEAN                  NOT NULL DEFAULT true,
    display_name VARCHAR(255)             NOT NULL,
    updated_at   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
INSERT INTO audit_config (event_type, enabled, display_name)
VALUES ('LOGIN', true, 'Inicio de sesion'),
       ('LOGOUT', true, 'Cierre de sesion'),
       ('PASSWORD_CHANGE', true, 'Cambio de contrasena'),
       ('RESET_PASSWORD_REQUEST', true, 'Solicitud de reset de contrasena'),
       ('RESET_PASSWORD_COMPLETE', true, 'Reset de contrasena completado'),
       ('SAVE_TIME_ENTRY', true, 'Guardar imputacion'),
       ('EDIT_TIME_ENTRY', true, 'Editar imputacion (admin)'),
       ('DELETE_TIME_ENTRY', true, 'Eliminar imputacion'),
       ('IMPORT_USERS_CSV', true, 'Importacion de usuarios por CSV'),
       ('IMPORT_PROJECTS_CSV', true, 'Importacion de proyectos por CSV'),
       ('CREATE_USER', true, 'Crear usuario'),
       ('UPDATE_USER', true, 'Actualizar usuario'),
       ('DEACTIVATE_USER', true, 'Desactivar usuario'),
       ('CREATE_PROJECT', true, 'Crear proyecto'),
       ('UPDATE_PROJECT', true, 'Actualizar proyecto'),
       ('HIERARCHY_CHANGE', true, 'Cambio en jerarquia'),
       ('ROLE_CHANGE', true, 'Cambio de rol'),
       ('EXPORT_REPORT', true, 'Exportacion de informe'),
       ('CONFIG_CHANGE', true, 'Cambio de configuracion');
-- ============================================================
-- USUARIO ADMIN POR DEFECTO (contrasena: ADMIN001, se cambia en primer login)
-- password_hash se genera con BCrypt a partir de "ADMIN001"
-- ============================================================
INSERT INTO users (employee_number, email, password_hash, first_name, last_name, system_role, first_login)
VALUES ('ADMIN001',
        'admin@imputar.com',
        crypt('ADMIN001', gen_salt('bf', 10)),
        'Admin',
        'Sistema',
        'ADMIN',
        true);
