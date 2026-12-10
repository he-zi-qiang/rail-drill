-- 数据完整性检查：在导入 schema.sql + seed.sql 后执行（逻辑外键由应用层保证，库中不建物理外键）
-- 一、参照完整性：13 组逻辑外键，统计子表中找不到父表记录的行数，期望全部为 0
SELECT 'sys_user.dept_id -> sys_dept' AS fk, COUNT(*) AS orphans FROM sys_user c LEFT JOIN sys_dept p ON c.dept_id = p.id WHERE c.dept_id IS NOT NULL AND p.id IS NULL
UNION ALL SELECT 'sys_user_role.user_id -> sys_user', COUNT(*) FROM sys_user_role c LEFT JOIN sys_user p ON c.user_id = p.id WHERE p.id IS NULL
UNION ALL SELECT 'sys_user_role.role_id -> sys_role', COUNT(*) FROM sys_user_role c LEFT JOIN sys_role p ON c.role_id = p.id WHERE p.id IS NULL
UNION ALL SELECT 'sys_role_menu.menu_id -> sys_menu', COUNT(*) FROM sys_role_menu c LEFT JOIN sys_menu p ON c.menu_id = p.id WHERE p.id IS NULL
UNION ALL SELECT 'kb_chunk.doc_id -> kb_document', COUNT(*) FROM kb_chunk c LEFT JOIN kb_document p ON c.doc_id = p.id WHERE p.id IS NULL
UNION ALL SELECT 'kp_chunk.chunk_id -> kb_chunk', COUNT(*) FROM kp_chunk c LEFT JOIN kb_chunk p ON c.chunk_id = p.id WHERE p.id IS NULL
UNION ALL SELECT 'question.kp_id -> knowledge_point', COUNT(*) FROM question c LEFT JOIN knowledge_point p ON c.kp_id = p.id WHERE c.kp_id IS NOT NULL AND p.id IS NULL
UNION ALL SELECT 'paper_question.question_id -> question', COUNT(*) FROM paper_question c LEFT JOIN question p ON c.question_id = p.id WHERE p.id IS NULL
UNION ALL SELECT 'exam_record.exam_id -> exam', COUNT(*) FROM exam_record c LEFT JOIN exam p ON c.exam_id = p.id WHERE p.id IS NULL
UNION ALL SELECT 'drill_node.script_id -> drill_script', COUNT(*) FROM drill_node c LEFT JOIN drill_script p ON c.script_id = p.id WHERE p.id IS NULL
UNION ALL SELECT 'drill_record.script_id -> drill_script', COUNT(*) FROM drill_record c LEFT JOIN drill_script p ON c.script_id = p.id WHERE p.id IS NULL
UNION ALL SELECT 'training_enroll.plan_id -> training_plan', COUNT(*) FROM training_enroll c LEFT JOIN training_plan p ON c.plan_id = p.id WHERE p.id IS NULL
UNION ALL SELECT 'certificate.drill_record_id -> drill_record', COUNT(*) FROM certificate c LEFT JOIN drill_record p ON c.drill_record_id = p.id WHERE p.id IS NULL;

-- 二、约束是否生效：每条语句都应被拒绝（1062 重复键、1048 非空），用 mysql --force 执行，最后回滚
START TRANSACTION;
INSERT INTO training_enroll (plan_id, user_id, status) SELECT plan_id, user_id, 'PENDING' FROM training_enroll LIMIT 1;
INSERT INTO exam_record (exam_id, user_id, status) SELECT exam_id, user_id, 'ANSWERING' FROM exam_record LIMIT 1;
INSERT INTO certificate (cert_no, user_id, post_id, plan_id, exam_record_id, drill_record_id, issue_date, expire_date) SELECT cert_no, user_id, post_id, plan_id, exam_record_id, drill_record_id, issue_date, expire_date FROM certificate LIMIT 1;
INSERT INTO drill_record (script_id, script_version, user_id, purpose) VALUES (NULL, 1, 11, 'PRACTICE');
ROLLBACK;
