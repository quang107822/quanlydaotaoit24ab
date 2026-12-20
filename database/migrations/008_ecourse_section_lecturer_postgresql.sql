BEGIN;

ALTER TABLE public.ecourse_sections
    ADD COLUMN IF NOT EXISTS lecturer_id uuid;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'fk_ecourse_sections_lecturer'
          AND conrelid = 'public.ecourse_sections'::regclass
    ) THEN
        ALTER TABLE public.ecourse_sections
            ADD CONSTRAINT fk_ecourse_sections_lecturer
            FOREIGN KEY (lecturer_id) REFERENCES public.employees(id);
    END IF;
END;
$$;

COMMIT;
