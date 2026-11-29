-- Migration tạo bảng app_users cho xác thực và phân quyền 3 vai trò (ADMIN, LECTURER, STUDENT)
-- Lưu ý: Giữ nguyên bảng dbo.users cũ để không ảnh hưởng dữ liệu hiện có.
SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF OBJECT_ID(N'dbo.app_users', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.app_users (
        id UNIQUEIDENTIFIER NOT NULL PRIMARY KEY,
        email NVARCHAR(150) NOT NULL,
        password NVARCHAR(255) NOT NULL,
        full_name NVARCHAR(150) NOT NULL,
        role NVARCHAR(20) NOT NULL,
        enabled BIT NOT NULL CONSTRAINT DF_app_users_enabled DEFAULT 1,
        student_id UNIQUEIDENTIFIER NULL,
        employee_id UNIQUEIDENTIFIER NULL,
        created_at DATETIME2(7) NOT NULL CONSTRAINT DF_app_users_created_at DEFAULT SYSDATETIME(),
        updated_at DATETIME2(7) NULL,
        CONSTRAINT UQ_app_users_email UNIQUE (email),
        CONSTRAINT CK_app_users_role CHECK (role IN (N'ADMIN', N'LECTURER', N'STUDENT'))
    );
END;

IF OBJECT_ID(N'dbo.students', N'U') IS NOT NULL
   AND NOT EXISTS (
       SELECT 1 FROM sys.foreign_keys
       WHERE name = N'FK_app_users_student' AND parent_object_id = OBJECT_ID(N'dbo.app_users')
   )
BEGIN
    -- Không ép FK nếu bảng students chưa có PK trên id; kiểm tra PK trước
    IF EXISTS (
        SELECT 1 FROM sys.key_constraints
        WHERE type = 'PK' AND parent_object_id = OBJECT_ID(N'dbo.students')
    )
    BEGIN
        ALTER TABLE dbo.app_users
            ADD CONSTRAINT FK_app_users_student
            FOREIGN KEY (student_id) REFERENCES dbo.students(id);
    END;
END;

IF OBJECT_ID(N'dbo.employees', N'U') IS NOT NULL
   AND NOT EXISTS (
       SELECT 1 FROM sys.foreign_keys
       WHERE name = N'FK_app_users_employee' AND parent_object_id = OBJECT_ID(N'dbo.app_users')
   )
BEGIN
    ALTER TABLE dbo.app_users
        ADD CONSTRAINT FK_app_users_employee
        FOREIGN KEY (employee_id) REFERENCES dbo.employees(id);
END;

COMMIT TRANSACTION;
