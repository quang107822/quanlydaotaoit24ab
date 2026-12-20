SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF COL_LENGTH(N'dbo.manager_students', N'valid_from') IS NULL
BEGIN
    ALTER TABLE dbo.manager_students ADD valid_from date NULL;
END;

IF COL_LENGTH(N'dbo.manager_students', N'valid_until') IS NULL
BEGIN
    ALTER TABLE dbo.manager_students ADD valid_until date NULL;
END;

UPDATE dbo.manager_students
SET valid_from = COALESCE(valid_from, CONVERT(date, created_at), CONVERT(date, GETDATE()))
WHERE valid_from IS NULL;

ALTER TABLE dbo.manager_students ALTER COLUMN valid_from date NOT NULL;

IF EXISTS (
    SELECT 1
    FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'dbo.manager_students')
      AND name = N'UX_manager_students_primary_active'
)
BEGIN
    DROP INDEX UX_manager_students_primary_active ON dbo.manager_students;
END;

IF NOT EXISTS (
    SELECT 1
    FROM sys.indexes
    WHERE object_id = OBJECT_ID(N'dbo.manager_students')
      AND name = N'IX_manager_students_student_role_active'
)
BEGIN
    CREATE INDEX IX_manager_students_student_role_active
        ON dbo.manager_students(student_id, role_type)
        WHERE deleted_at IS NULL;
END;

COMMIT TRANSACTION;
