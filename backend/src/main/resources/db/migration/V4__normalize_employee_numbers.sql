-- ============================================================
-- V4: numero de empleado de exactamente 6 digitos
-- ============================================================
UPDATE users
SET password_hash = crypt('000001', gen_salt('bf', 10)),
    first_login   = true
WHERE employee_number = 'ADMIN001'
  AND first_login = true;

UPDATE users
SET employee_number = '000001'
WHERE employee_number = 'ADMIN001';

UPDATE audit_events
SET employee_number = '000001'
WHERE employee_number = 'ADMIN001';

DO
$$
    DECLARE
        invalid_values TEXT;
    BEGIN
        SELECT string_agg(employee_number, ', ')
        INTO invalid_values
        FROM users
        WHERE employee_number !~ '^[0-9]{6}$';

        IF invalid_values IS NOT NULL THEN
            RAISE EXCEPTION 'Empleados con formato invalido (se requieren 6 digitos): %', invalid_values;
        END IF;
    END
$$;

ALTER TABLE users
    ADD CONSTRAINT chk_users_employee_number_format CHECK (employee_number ~ '^[0-9]{6}$');
