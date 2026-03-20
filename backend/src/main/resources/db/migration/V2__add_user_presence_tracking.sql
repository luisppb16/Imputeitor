/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

-- ============================================================
-- V2: Seguimiento de ultima actividad de usuario
-- ============================================================
ALTER TABLE users
    ADD COLUMN IF NOT EXISTS last_seen_at TIMESTAMP WITH TIME ZONE;

CREATE INDEX IF NOT EXISTS idx_users_last_seen_at ON users (last_seen_at);

-- Inicializa con la fecha de creacion para evitar nulos historicos.
UPDATE users
SET last_seen_at = created_at
WHERE last_seen_at IS NULL;

