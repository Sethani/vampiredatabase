INSERT INTO users (username, display_name, password_hash, language_id, active)
VALUES
    (
        'test',
        'Test User',
        '$2a$12$7kgMmgy7b35V7roDBkQz..J14vyoCmRSyI3VWvj/SfGyH4LLH8KDi',
        'EN',
        TRUE
    ),
    (
        'admin',
        'Admin User',
        '$2a$12$7kgMmgy7b35V7roDBkQz..J14vyoCmRSyI3VWvj/SfGyH4LLH8KDi',
        'EN',
        TRUE
    )
ON CONFLICT (username) DO UPDATE
SET display_name = EXCLUDED.display_name,
    password_hash = EXCLUDED.password_hash,
    language_id = EXCLUDED.language_id,
    active = EXCLUDED.active,
    updated_at = NOW();

INSERT INTO user_permission (user_id, index_user_permission_id)
SELECT u.id, iup.id
FROM users u
JOIN index_user_permission iup
    ON iup.name = 'Read'
WHERE u.username IN ('test', 'admin')
ON CONFLICT (user_id, index_user_permission_id) DO NOTHING;

INSERT INTO user_permission (user_id, index_user_permission_id)
SELECT u.id, iup.id
FROM users u
JOIN index_user_permission iup
    ON iup.name = 'Admin'
WHERE u.username = 'admin'
ON CONFLICT (user_id, index_user_permission_id) DO NOTHING;
