IF COL_LENGTH('dbo.app_users', 'must_change_password') IS NULL
BEGIN
    ALTER TABLE dbo.app_users
        ADD must_change_password BIT NOT NULL
        CONSTRAINT DF_app_users_must_change DEFAULT 0;
END;