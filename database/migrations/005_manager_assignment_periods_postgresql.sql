BEGIN;

ALTER TABLE public.manager_students
    ADD COLUMN IF NOT EXISTS valid_from date;

ALTER TABLE public.manager_students
    ADD COLUMN IF NOT EXISTS valid_until date;

UPDATE public.manager_students
SET valid_from = COALESCE(valid_from, created_at::date, CURRENT_DATE)
WHERE valid_from IS NULL;

ALTER TABLE public.manager_students
    ALTER COLUMN valid_from SET NOT NULL;

DROP INDEX IF EXISTS public.ux_manager_students_primary_active;

CREATE INDEX IF NOT EXISTS ix_manager_students_student_role_active
    ON public.manager_students (student_id, role_type)
    WHERE deleted_at IS NULL;

COMMIT;
