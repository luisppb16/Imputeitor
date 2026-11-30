-- ============================================================
-- V5: activacion de cuenta por token
-- ============================================================
CREATE TABLE account_activation_tokens
(
    id         UUID PRIMARY KEY                  DEFAULT gen_random_uuid(),
    user_id    UUID                     NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token      VARCHAR(255) UNIQUE      NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    used       BOOLEAN                  NOT NULL DEFAULT false,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_activation_tokens_user ON account_activation_tokens (user_id);
CREATE UNIQUE INDEX uq_activation_active_user ON account_activation_tokens (user_id) WHERE used = false;

INSERT INTO audit_config (event_type, enabled, display_name)
VALUES ('ACCOUNT_ACTIVATED', true, 'Cuenta activada'),
       ('ACTIVATION_EMAIL_SENT', true, 'Email de activacion enviado')
ON CONFLICT (event_type) DO NOTHING;
