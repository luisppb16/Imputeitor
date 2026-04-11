-- Prevent duplicate time entries for the same user, project, and date
ALTER TABLE time_entries
    ADD CONSTRAINT uq_user_project_date UNIQUE (user_id, project_id, entry_date);