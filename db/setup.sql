-- ACQAS MySQL Database Setup & Useful Commands for MySQL Command Line Client
-- Hibernate (spring.jpa.hibernate.ddl-auto=update) also creates/updates tables automatically on app startup.

CREATE DATABASE IF NOT EXISTS acqas
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE acqas;

-- Optional: Create a dedicated MySQL user for ACQAS (or use root)
-- CREATE USER IF NOT EXISTS 'acqas_user'@'localhost' IDENTIFIED BY 'change_me';
-- GRANT ALL PRIVILEGES ON acqas.* TO 'acqas_user'@'localhost';
-- FLUSH PRIVILEGES;

-- Useful inspection queries after running ACQAS:
-- SHOW TABLES;
-- SELECT id, username, email, created_at FROM users;
-- SELECT id, user_id, title, detected_language, score, status, total_issues, analysis_engine, created_at FROM code_analyses ORDER BY created_at DESC;
-- SELECT id, analysis_id, line_number, severity, category, title FROM analysis_issues ORDER BY analysis_id DESC, sort_order ASC;
