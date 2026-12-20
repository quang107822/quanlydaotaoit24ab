SET QUOTED_IDENTIFIER ON;
SET XACT_ABORT ON;

BEGIN TRY
    BEGIN TRANSACTION;

    IF OBJECT_ID(N'dbo.course_registrations', N'U') IS NULL
       OR OBJECT_ID(N'dbo.students', N'U') IS NULL
    BEGIN
        ;THROW 51000, 'Required tables dbo.course_registrations and dbo.students must exist.', 1;
    END;

    IF EXISTS (
        SELECT 1
        FROM dbo.course_registrations registration
        WHERE NOT EXISTS (
            SELECT 1
            FROM dbo.students student
            WHERE student.id = registration.student_id
        )
    )
    BEGIN
        ;THROW 51001, 'Existing registrations reference students missing from dbo.students. Migration aborted to preserve existing data.', 1;
    END;

    IF EXISTS (
        SELECT student.id
        FROM dbo.students student
        GROUP BY student.id
        HAVING COUNT(*) > 1
    )
    BEGIN
        ;THROW 51002, 'dbo.students contains duplicate IDs. Migration aborted before adding the required unique key.', 1;
    END;

    IF NOT EXISTS (
        SELECT 1
        FROM sys.indexes
        WHERE object_id = OBJECT_ID(N'dbo.students')
          AND name = N'UX_students_id'
          AND is_unique = 1
    )
    BEGIN
        CREATE UNIQUE INDEX UX_students_id ON dbo.students(id);
    END;

    IF EXISTS (
        SELECT 1
        FROM sys.foreign_keys
        WHERE parent_object_id = OBJECT_ID(N'dbo.course_registrations')
          AND name = N'FK_cr_student'
          AND referenced_object_id <> OBJECT_ID(N'dbo.students')
    )
    BEGIN
        ALTER TABLE dbo.course_registrations
            DROP CONSTRAINT FK_cr_student;
    END;

    IF NOT EXISTS (
        SELECT 1
        FROM sys.foreign_keys
        WHERE parent_object_id = OBJECT_ID(N'dbo.course_registrations')
          AND name = N'FK_cr_student'
          AND referenced_object_id = OBJECT_ID(N'dbo.students')
    )
    BEGIN
        ALTER TABLE dbo.course_registrations WITH CHECK
            ADD CONSTRAINT FK_cr_student
                FOREIGN KEY (student_id) REFERENCES dbo.students(id);
    END;

    ALTER TABLE dbo.course_registrations CHECK CONSTRAINT FK_cr_student;

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0
    BEGIN
        ROLLBACK TRANSACTION;
    END;

    THROW;
END CATCH;
