-- ============================================================
-- V6: aprobacion por linea de imputacion
-- ============================================================
ALTER TABLE time_entries
    ADD COLUMN status           VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    ADD COLUMN rejection_reason VARCHAR(500),
    ADD COLUMN reviewed_by      UUID REFERENCES users (id),
    ADD COLUMN reviewed_at      TIMESTAMP WITH TIME ZONE;

UPDATE time_entries
SET status      = 'APPROVED',
    reviewed_at = updated_at
WHERE status = 'PENDING';

ALTER TABLE time_entries
    ADD CONSTRAINT chk_time_entries_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CLOSED'));

ALTER TABLE time_entries
    ADD CONSTRAINT chk_time_entries_rejection_reason CHECK (status <> 'REJECTED' OR rejection_reason IS NOT NULL);

CREATE INDEX idx_time_entries_user_status_date ON time_entries (user_id, status, entry_date);

INSERT INTO audit_config (event_type, enabled, display_name)
VALUES ('APPROVE_TIME_ENTRY', true, 'Aprobar imputacion'),
       ('REJECT_TIME_ENTRY', true, 'Rechazar imputacion'),
       ('CLOSE_TIME_ENTRY', true, 'Cerrar imputacion')
ON CONFLICT (event_type) DO NOTHING;
