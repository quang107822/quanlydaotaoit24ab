DECLARE @sid UNIQUEIDENTIFIER = (
    SELECT TOP 1 r.student_id
    FROM dbo.course_registrations r
    WHERE r.status = 1 AND r.deleted_at IS NULL AND r.ecourse_section_id IS NOT NULL
    ORDER BY r.registered_at);

UPDATE dbo.app_users
SET student_id = @sid,
    full_name  = (SELECT full_name FROM dbo.students WHERE id = @sid)
WHERE email = 'student@school.edu.vn';

SELECT email, student_id, full_name FROM dbo.app_users WHERE email = 'student@school.edu.vn';