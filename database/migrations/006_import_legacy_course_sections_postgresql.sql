BEGIN;

DO $migration$
BEGIN
    IF to_regclass('public.course_sections') IS NULL
       OR to_regclass('public.ecourse_sections') IS NULL
       OR to_regclass('public.courses') IS NULL
       OR to_regclass('public.semesters') IS NULL THEN
        RAISE EXCEPTION 'Required course_sections, ecourse_sections, courses, and semesters tables must already exist';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM public.course_sections cs
        LEFT JOIN public.courses c ON c.id = cs.course_id
        LEFT JOIN public.semesters sem ON sem.id = cs.semester_id
        WHERE cs.deleted_at IS NULL
          AND cs.is_active IS DISTINCT FROM FALSE
          AND (
              cs.id IS NULL
              OR cs.code IS NULL
              OR btrim(cs.code) = ''
              OR length(cs.code) > 50
              OR c.id IS NULL
              OR sem.id IS NULL
              OR c.code IS NULL
              OR btrim(c.code) = ''
              OR length(c.code) > 100
              OR c.name IS NULL
              OR btrim(c.name) = ''
              OR length(c.name) > 255
              OR c.credits IS NULL
              OR c.credits <= 0
              OR c.credits <> trunc(c.credits)
              OR cs.max_students IS NULL
              OR cs.max_students <= 0
              OR cs.status IS NULL
              OR lower(btrim(cs.status)) NOT IN ('đang mở', 'đã hủy', 'đã khóa')
          )
    ) THEN
        RAISE EXCEPTION 'Legacy course sections contain values that cannot be represented by ecourse_sections';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM public.course_sections cs
        JOIN public.ecourse_sections e
          ON e.semester_id = cs.semester_id
         AND lower(e.code) = lower(cs.code)
         AND e.id <> cs.id
        WHERE cs.deleted_at IS NULL
          AND cs.is_active IS DISTINCT FROM FALSE
    ) THEN
        RAISE EXCEPTION 'A legacy class code already exists in ecourse_sections for the same semester';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM public.course_sections cs
        JOIN public.ecourse_sections e ON e.id = cs.id
        WHERE cs.deleted_at IS NULL
          AND cs.is_active IS DISTINCT FROM FALSE
          AND (
              e.course_id IS DISTINCT FROM cs.course_id
              OR e.semester_id IS DISTINCT FROM cs.semester_id
              OR e.code IS DISTINCT FROM cs.code
          )
    ) THEN
        RAISE EXCEPTION 'A legacy class UUID is already used by a different ecourse_section';
    END IF;
END
$migration$;

INSERT INTO public.ecourse_sections (
    id,
    course_id,
    semester_id,
    code,
    course_code,
    course_name,
    credits,
    max_capacity,
    current_enrolled,
    status,
    row_version,
    created_at,
    updated_at,
    deleted_at
)
SELECT cs.id,
       cs.course_id,
       cs.semester_id,
       cs.code,
       c.code,
       c.name,
       c.credits::integer,
       cs.max_students,
       0,
       CASE lower(btrim(cs.status))
           WHEN 'đang mở' THEN 1
           WHEN 'đã hủy' THEN 2
           WHEN 'đã khóa' THEN 3
       END,
       0,
       COALESCE(cs.created_at, CURRENT_TIMESTAMP),
       cs.updated_at,
       NULL
FROM public.course_sections cs
JOIN public.courses c ON c.id = cs.course_id
JOIN public.semesters sem ON sem.id = cs.semester_id
WHERE cs.deleted_at IS NULL
  AND cs.is_active IS DISTINCT FROM FALSE
ON CONFLICT (id) DO NOTHING;

DO $verification$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM public.course_sections cs
        LEFT JOIN public.ecourse_sections e ON e.id = cs.id
        WHERE cs.deleted_at IS NULL
          AND cs.is_active IS DISTINCT FROM FALSE
          AND e.id IS NULL
    ) THEN
        RAISE EXCEPTION 'Some active legacy course sections were not imported';
    END IF;
END
$verification$;

COMMIT;
