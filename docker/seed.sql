INSERT INTO users (employee_number,
                   email,
                   password_hash,
                   first_name,
                   last_name,
                   system_role,
                   first_login,
                   active)
SELECT to_char(n, 'FM000000'),
       'empleado' || to_char(n, 'FM000000') || '@example.com',
       crypt(to_char(n, 'FM000000'), gen_salt('bf', 10)),
       'Empleado',
       to_char(n, 'FM000000'),
       'USER',
       true,
       true
FROM generate_series(2, 11) AS n
ON CONFLICT (employee_number) DO NOTHING;

UPDATE users
SET last_seen_at = NOW()
WHERE employee_number IN ('000002', '000003', '000004')
  AND last_seen_at IS NULL;

INSERT INTO projects (code, name, description, active, weekly_target_hours_override)
VALUES ('PRJ-001', 'Portal del Cliente', 'Portal web corporativo', true, 35.0),
       ('PRJ-002', 'Migracion ERP', 'Migracion del sistema de gestion', true, NULL),
       ('PRJ-003', 'Soporte Interno', 'Soporte a usuarios internos', true, 20.0),
       ('PRJ-004', 'App Movil', 'Aplicacion movil de campo', true, NULL),
       ('PRJ-005', 'Proyecto Antiguo', 'Proyecto cerrado y conservado para historico', false, NULL)
ON CONFLICT (code) DO NOTHING;

INSERT INTO weekly_target_config (target_hours, daily_max_hours, warn_on_exceed)
SELECT 40.0, 10.0, true
WHERE NOT EXISTS (SELECT 1 FROM weekly_target_config);

INSERT INTO audit_config (event_type, enabled, display_name)
VALUES ('ACCOUNT_ACTIVATED', true, 'Cuenta activada'),
       ('ACTIVATION_EMAIL_SENT', true, 'Email de activacion enviado'),
       ('APPROVE_TIME_ENTRY', true, 'Aprobar imputacion'),
       ('CLOSE_TIME_ENTRY', true, 'Cerrar imputacion'),
       ('CONFIG_CHANGE', true, 'Cambio de configuracion'),
       ('CREATE_PROJECT', true, 'Crear proyecto'),
       ('CREATE_USER', true, 'Crear usuario'),
       ('DEACTIVATE_USER', true, 'Desactivar usuario'),
       ('DELETE_TIME_ENTRY', true, 'Eliminar imputacion'),
       ('EDIT_TIME_ENTRY', true, 'Editar imputacion (admin)'),
       ('EXPORT_REPORT', true, 'Exportacion de informe'),
       ('HIERARCHY_CHANGE', true, 'Cambio en jerarquia'),
       ('IMPORT_PROJECTS_CSV', true, 'Importacion de proyectos por CSV'),
       ('IMPORT_USERS_CSV', true, 'Importacion de usuarios por CSV'),
       ('LOGIN', true, 'Inicio de sesion'),
       ('LOGOUT', true, 'Cierre de sesion'),
       ('PASSWORD_CHANGE', true, 'Cambio de contrasena'),
       ('REJECT_TIME_ENTRY', true, 'Rechazar imputacion'),
       ('RESET_PASSWORD_COMPLETE', true, 'Reset de contrasena completado'),
       ('RESET_PASSWORD_REQUEST', true, 'Solicitud de reset de contrasena'),
       ('ROLE_CHANGE', true, 'Cambio de rol'),
       ('SAVE_TIME_ENTRY', true, 'Guardar imputacion'),
       ('UPDATE_PROJECT', true, 'Actualizar proyecto'),
       ('UPDATE_USER', true, 'Actualizar usuario')
ON CONFLICT (event_type) DO NOTHING;

WITH links(superior_employee, subordinate_employee) AS (VALUES ('000002', '000003'),
                                                               ('000002', '000004'),
                                                               ('000002', '000005'),
                                                               ('000002', '000009'),
                                                               ('000002', '000010'),
                                                               ('000002', '000011'),
                                                               ('000003', '000006'),
                                                               ('000003', '000007'),
                                                               ('000006', '000008'))
INSERT
INTO hierarchy_links (superior_id, subordinate_id, created_by)
SELECT superior.id, subordinate.id, admin.id
FROM links
         JOIN users superior ON superior.employee_number = links.superior_employee
         JOIN users subordinate ON subordinate.employee_number = links.subordinate_employee
         CROSS JOIN (SELECT id FROM users WHERE employee_number = '000001') admin
ON CONFLICT (superior_id, subordinate_id) DO NOTHING;

WITH links(superior_employee, subordinate_employee) AS (VALUES ('000002', '000003'),
                                                               ('000002', '000004'),
                                                               ('000002', '000005'),
                                                               ('000002', '000009'),
                                                               ('000002', '000010'),
                                                               ('000002', '000011'),
                                                               ('000003', '000006'),
                                                               ('000003', '000007'),
                                                               ('000006', '000008'))
INSERT
INTO hierarchy_history (superior_id, subordinate_id, action, valid_from, changed_by)
SELECT superior.id, subordinate.id, 'CREATED', NOW() - INTERVAL '7 days', admin.id
FROM links
         JOIN users superior ON superior.employee_number = links.superior_employee
         JOIN users subordinate ON subordinate.employee_number = links.subordinate_employee
         CROSS JOIN (SELECT id FROM users WHERE employee_number = '000001') admin
WHERE NOT EXISTS (SELECT 1
                  FROM hierarchy_history history
                  WHERE history.superior_id = superior.id
                    AND history.subordinate_id = subordinate.id
                    AND history.action = 'CREATED');

INSERT INTO hierarchy_history (superior_id,
                               subordinate_id,
                               action,
                               valid_from,
                               valid_to,
                               changed_by)
SELECT superior.id, subordinate.id, 'DELETED', NOW() - INTERVAL '30 days', NOW() - INTERVAL '15 days', admin.id
FROM users superior
         JOIN users subordinate ON subordinate.employee_number = '000008'
         CROSS JOIN (SELECT id FROM users WHERE employee_number = '000001') admin
WHERE superior.employee_number = '000004'
  AND NOT EXISTS (SELECT 1
                  FROM hierarchy_history history
                  WHERE history.superior_id = superior.id
                    AND history.subordinate_id = subordinate.id
                    AND history.action = 'DELETED');

WITH data(employee_number, project_code, days_ago, hours, status, reason, notes) AS (VALUES ('000002', 'PRJ-001', 1,
                                                                                             8.0, 'APPROVED', NULL,
                                                                                             'Implante de facturacion'),
                                                                                            ('000002', 'PRJ-002', 2,
                                                                                             4.0, 'PENDING', NULL,
                                                                                             'Analisis de migracion'),
                                                                                            ('000002', 'PRJ-001', 3,
                                                                                             6.0, 'CLOSED', NULL,
                                                                                             'Cierre de sprint'),
                                                                                            ('000003', 'PRJ-002', 1,
                                                                                             7.0, 'APPROVED', NULL,
                                                                                             'Migracion de datos'),
                                                                                            ('000003', 'PRJ-003', 2,
                                                                                             3.0, 'REJECTED',
                                                                                             'Horas incorrectas',
                                                                                             'Soporte'),
                                                                                            ('000003', 'PRJ-001', 4,
                                                                                             8.0, 'APPROVED', NULL,
                                                                                             'Portal'),
                                                                                            ('000004', 'PRJ-003', 1,
                                                                                             5.0, 'PENDING', NULL,
                                                                                             'Incidencias'),
                                                                                            ('000004', 'PRJ-004', 2,
                                                                                             6.0, 'APPROVED', NULL,
                                                                                             'Pantallas moviles'),
                                                                                            ('000005', 'PRJ-001', 1,
                                                                                             8.0, 'APPROVED', NULL,
                                                                                             'Frontend'),
                                                                                            ('000005', 'PRJ-002', 3,
                                                                                             4.0, 'CLOSED', NULL,
                                                                                             'Migracion'),
                                                                                            ('000006', 'PRJ-002', 1,
                                                                                             6.0, 'PENDING', NULL,
                                                                                             'ETL'),
                                                                                            ('000006', 'PRJ-003', 2,
                                                                                             5.0, 'APPROVED', NULL,
                                                                                             'Soporte'),
                                                                                            ('000007', 'PRJ-004', 1,
                                                                                             7.0, 'APPROVED', NULL,
                                                                                             'API movil'),
                                                                                            ('000007', 'PRJ-001', 2,
                                                                                             3.0, 'PENDING', NULL,
                                                                                             'Maquetas'),
                                                                                            ('000008', 'PRJ-003', 1,
                                                                                             4.0, 'REJECTED',
                                                                                             'Proyecto incorrecto',
                                                                                             'Soporte'),
                                                                                            ('000008', 'PRJ-002', 3,
                                                                                             6.0, 'APPROVED', NULL,
                                                                                             'Migracion'),
                                                                                            ('000009', 'PRJ-001', 1,
                                                                                             8.0, 'CLOSED', NULL,
                                                                                             'Portal'),
                                                                                            ('000009', 'PRJ-004', 2,
                                                                                             2.0, 'PENDING', NULL,
                                                                                             'Pruebas'),
                                                                                            ('000010', 'PRJ-002', 1,
                                                                                             5.0, 'APPROVED', NULL,
                                                                                             'ETL'),
                                                                                            ('000010', 'PRJ-003', 3,
                                                                                             5.0, 'PENDING', NULL,
                                                                                             'Soporte'),
                                                                                            ('000011', 'PRJ-004', 1,
                                                                                             6.0, 'APPROVED', NULL,
                                                                                             'App'),
                                                                                            ('000011', 'PRJ-001', 2,
                                                                                             4.0, 'REJECTED',
                                                                                             'Falta detalle', 'Portal'))
INSERT
INTO time_entries (user_id,
                   project_id,
                   entry_date,
                   hours,
                   notes,
                   status,
                   rejection_reason,
                   reviewed_by,
                   reviewed_at,
                   last_modified_by)
SELECT employee.id,
       project.id,
       CURRENT_DATE - data.days_ago,
       data.hours,
       data.notes,
       data.status,
       data.reason,
       CASE WHEN data.status = 'PENDING' THEN NULL ELSE admin.id END,
       CASE WHEN data.status = 'PENDING' THEN NULL ELSE NOW() END,
       CASE WHEN data.status = 'PENDING' THEN NULL ELSE admin.id END
FROM data
         JOIN users employee ON employee.employee_number = data.employee_number
         JOIN projects project ON project.code = data.project_code
         CROSS JOIN (SELECT id FROM users WHERE employee_number = '000001') admin
ON CONFLICT (user_id, project_id, entry_date) DO NOTHING;

INSERT INTO audit_events (event_type, user_id, employee_number, ip_address, description, created_at)
SELECT 'LOGIN',
       employee.id,
       employee.employee_number,
       '127.0.0.1',
       'Login de datos de prueba',
       NOW() - INTERVAL '5 hours'
FROM users employee
WHERE employee.employee_number = '000002'
  AND NOT EXISTS (SELECT 1
                  FROM audit_events event
                  WHERE event.event_type = 'LOGIN'
                    AND event.description = 'Login de datos de prueba');

INSERT INTO audit_events (event_type,
                          user_id,
                          employee_number,
                          target_id,
                          target_type,
                          new_value,
                          ip_address,
                          description,
                          created_at)
SELECT 'SAVE_TIME_ENTRY',
       employee.id,
       employee.employee_number,
       entry.id::text,
       'TimeEntry',
       entry.hours::text || 'h',
       '127.0.0.1',
       'Imputacion guardada de datos de prueba',
       NOW() - INTERVAL '4 hours'
FROM time_entries entry
         JOIN users employee ON employee.id = entry.user_id
         JOIN projects project ON project.id = entry.project_id
WHERE employee.employee_number = '000002'
  AND project.code = 'PRJ-002'
  AND entry.entry_date = CURRENT_DATE - 2
  AND NOT EXISTS (SELECT 1
                  FROM audit_events event
                  WHERE event.event_type = 'SAVE_TIME_ENTRY'
                    AND event.description = 'Imputacion guardada de datos de prueba');

INSERT INTO audit_events (event_type,
                          user_id,
                          employee_number,
                          target_id,
                          target_type,
                          new_value,
                          ip_address,
                          description,
                          created_at)
SELECT 'APPROVE_TIME_ENTRY',
       admin.id,
       admin.employee_number,
       entry.id::text,
       'TimeEntry',
       entry.status,
       '127.0.0.1',
       'Aprobacion de datos de prueba',
       NOW() - INTERVAL '3 hours'
FROM time_entries entry
         JOIN users employee ON employee.id = entry.user_id
         JOIN users admin ON admin.employee_number = '000001'
WHERE employee.employee_number = '000002'
  AND entry.status = 'APPROVED'
  AND NOT EXISTS (SELECT 1
                  FROM audit_events event
                  WHERE event.event_type = 'APPROVE_TIME_ENTRY'
                    AND event.description = 'Aprobacion de datos de prueba')
ORDER BY entry.entry_date DESC
LIMIT 1;

INSERT INTO audit_events (event_type,
                          user_id,
                          employee_number,
                          target_id,
                          target_type,
                          old_value,
                          new_value,
                          ip_address,
                          description,
                          created_at)
SELECT 'REJECT_TIME_ENTRY',
       admin.id,
       admin.employee_number,
       entry.id::text,
       'TimeEntry',
       'PENDING',
       'REJECTED',
       '127.0.0.1',
       'Rechazo de datos de prueba',
       NOW() - INTERVAL '2 hours'
FROM time_entries entry
         JOIN users admin ON admin.employee_number = '000001'
WHERE entry.status = 'REJECTED'
  AND NOT EXISTS (SELECT 1
                  FROM audit_events event
                  WHERE event.event_type = 'REJECT_TIME_ENTRY'
                    AND event.description = 'Rechazo de datos de prueba')
LIMIT 1;

INSERT INTO audit_events (event_type,
                          user_id,
                          employee_number,
                          target_type,
                          new_value,
                          ip_address,
                          description,
                          created_at)
SELECT 'HIERARCHY_CHANGE',
       admin.id,
       admin.employee_number,
       'HierarchyLink',
       '000002->000003',
       '127.0.0.1',
       'Cambio de jerarquia de datos de prueba',
       NOW() - INTERVAL '6 hours'
FROM users admin
WHERE admin.employee_number = '000001'
  AND NOT EXISTS (SELECT 1
                  FROM audit_events event
                  WHERE event.event_type = 'HIERARCHY_CHANGE'
                    AND event.description = 'Cambio de jerarquia de datos de prueba');

INSERT INTO audit_events (event_type,
                          user_id,
                          employee_number,
                          target_type,
                          new_value,
                          ip_address,
                          description,
                          created_at)
SELECT 'EXPORT_REPORT',
       admin.id,
       admin.employee_number,
       'Report',
       'XLSX',
       '127.0.0.1',
       'Exportacion de datos de prueba',
       NOW() - INTERVAL '1 hour'
FROM users admin
WHERE admin.employee_number = '000001'
  AND NOT EXISTS (SELECT 1
                  FROM audit_events event
                  WHERE event.event_type = 'EXPORT_REPORT'
                    AND event.description = 'Exportacion de datos de prueba');

INSERT INTO audit_events (event_type,
                          user_id,
                          employee_number,
                          target_type,
                          old_value,
                          new_value,
                          ip_address,
                          description,
                          created_at)
SELECT 'CONFIG_CHANGE',
       admin.id,
       admin.employee_number,
       'WeeklyTargetConfig',
       '40/10',
       '40/10',
       '127.0.0.1',
       'Cambio de configuracion de datos de prueba',
       NOW() - INTERVAL '30 minutes'
FROM users admin
WHERE admin.employee_number = '000001'
  AND NOT EXISTS (SELECT 1
                  FROM audit_events event
                  WHERE event.event_type = 'CONFIG_CHANGE'
                    AND event.description = 'Cambio de configuracion de datos de prueba');

INSERT INTO account_activation_tokens (user_id, token, expires_at, used, created_at)
SELECT id, 'demo-activation-token-000011', NOW() - INTERVAL '1 day', true, NOW() - INTERVAL '10 days'
FROM users
WHERE employee_number = '000011'
ON CONFLICT (token) DO NOTHING;

INSERT INTO password_reset_tokens (user_id, token, expires_at, used, created_at)
SELECT id, 'demo-reset-token-000010', NOW() - INTERVAL '1 day', true, NOW() - INTERVAL '10 days'
FROM users
WHERE employee_number = '000010'
ON CONFLICT (token) DO NOTHING;
