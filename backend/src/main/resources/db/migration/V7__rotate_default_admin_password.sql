UPDATE users
SET password_hash = crypt(gen_random_uuid()::text, gen_salt('bf', 10)),
    first_login   = true
WHERE employee_number = '000001'
  AND first_login = true;
