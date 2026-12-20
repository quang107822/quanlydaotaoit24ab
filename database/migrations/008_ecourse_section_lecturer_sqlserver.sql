SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF COL_LENGTH(N'dbo.ecourse_sections', N'lecturer_id') IS NULL
BEGIN
    ALTER TABLE dbo.ecourse_sections ADD lecturer_id uniqueidentifier NULL;
END;

IF NOT EXISTS (
    SELECT 1
    FROM sys.foreign_keys
    WHERE name = N'FK_ecourse_sections_lecturer'
      AND parent_object_id = OBJECT_ID(N'dbo.ecourse_sections')
)
BEGIN
    ALTER TABLE dbo.ecourse_sections
        ADD CONSTRAINT FK_ecourse_sections_lecturer
        FOREIGN KEY (lecturer_id) REFERENCES dbo.employees(id);
END;

COMMIT TRANSACTION;
