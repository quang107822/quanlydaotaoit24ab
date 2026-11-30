-- Migration tạo bảng section_grades lưu điểm tổng kết theo từng đăng ký học phần
SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF OBJECT_ID(N'dbo.section_grades', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.section_grades (
        id UNIQUEIDENTIFIER NOT NULL PRIMARY KEY,
        course_registration_id UNIQUEIDENTIFIER NOT NULL,
        final_score DECIMAL(4, 2) NULL,
        is_locked BIT NOT NULL CONSTRAINT DF_section_grades_is_locked DEFAULT 0,
        graded_by UNIQUEIDENTIFIER NULL,
        graded_at DATETIME2(7) NULL,
        created_at DATETIME2(7) NOT NULL CONSTRAINT DF_section_grades_created_at DEFAULT SYSDATETIME(),
        CONSTRAINT UQ_section_grades_registration UNIQUE (course_registration_id),
        CONSTRAINT CK_section_grades_score CHECK (final_score IS NULL OR (final_score >= 0 AND final_score <= 10)),
        CONSTRAINT FK_section_grades_registration FOREIGN KEY (course_registration_id) REFERENCES dbo.course_registrations(id)
    );
END;

IF OBJECT_ID(N'dbo.app_users', N'U') IS NOT NULL
   AND NOT EXISTS (
       SELECT 1 FROM sys.foreign_keys
       WHERE name = N'FK_section_grades_graded_by' AND parent_object_id = OBJECT_ID(N'dbo.section_grades')
   )
BEGIN
    ALTER TABLE dbo.section_grades
        ADD CONSTRAINT FK_section_grades_graded_by
        FOREIGN KEY (graded_by) REFERENCES dbo.app_users(id);
END;

COMMIT TRANSACTION;
