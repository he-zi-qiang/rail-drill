-- 城轨应急演练考核系统 建表脚本（MySQL 8.4，需启动参数 ngram_token_size=2）
-- 约定：主键 bigint 自增；逻辑外键（应用层校验，不建物理外键）；通用字段 create_time / update_time / deleted
CREATE DATABASE IF NOT EXISTS rail_drill DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE rail_drill;

-- ========== M3 用户与权限 ==========
CREATE TABLE sys_dept (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  parent_id BIGINT NOT NULL DEFAULT 0 COMMENT '上级部门，0 为根',
  dept_name VARCHAR(64) NOT NULL,
  dept_type VARCHAR(16) NOT NULL COMMENT 'COMPANY / LINE_CENTER / STATION',
  leader_user_id BIGINT NULL COMMENT '负责人 -> sys_user.id',
  sort INT NOT NULL DEFAULT 0,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0
) COMMENT '部门';

CREATE TABLE sys_post (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  post_code VARCHAR(32) NOT NULL UNIQUE,
  post_name VARCHAR(32) NOT NULL COMMENT '站务员 / 行车值班员 / 值班站长',
  cert_valid_months INT NOT NULL DEFAULT 24,
  exam_pass_score DECIMAL(5,2) NOT NULL DEFAULT 60,
  drill_pass_score DECIMAL(5,2) NOT NULL DEFAULT 80
) COMMENT '岗位';

CREATE TABLE sys_user (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(32) NOT NULL UNIQUE,
  password VARCHAR(100) NOT NULL COMMENT 'BCrypt',
  real_name VARCHAR(32) NOT NULL,
  employee_no VARCHAR(32) NULL,
  dept_id BIGINT NULL COMMENT '-> sys_dept.id',
  post_id BIGINT NULL COMMENT '-> sys_post.id',
  entry_date DATE NULL,
  phone VARCHAR(20) NULL,
  status TINYINT NOT NULL DEFAULT 1 COMMENT '1 正常 0 停用',
  login_fail_count INT NOT NULL DEFAULT 0,
  lock_until DATETIME NULL COMMENT '连续失败 5 次锁定 15 分钟',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  KEY idx_user_dept (dept_id)
) COMMENT '用户与学员档案';

CREATE TABLE sys_role (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  role_code VARCHAR(32) NOT NULL UNIQUE COMMENT 'ADMIN / TRAIN_ADMIN / INSTRUCTOR / STUDENT / DEPT_LEADER',
  role_name VARCHAR(32) NOT NULL,
  data_scope VARCHAR(8) NOT NULL DEFAULT 'SELF' COMMENT 'ALL / DEPT / SELF',
  status TINYINT NOT NULL DEFAULT 1
) COMMENT '角色';

CREATE TABLE sys_user_role (
  user_id BIGINT NOT NULL, role_id BIGINT NOT NULL,
  PRIMARY KEY (user_id, role_id)
) COMMENT '用户角色';

CREATE TABLE sys_menu (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  parent_id BIGINT NOT NULL DEFAULT 0,
  menu_name VARCHAR(32) NOT NULL,
  path VARCHAR(128) NULL,
  icon VARCHAR(32) NULL COMMENT '图标（Element Plus 图标名）',
  perms VARCHAR(64) NULL COMMENT '权限标识',
  menu_type CHAR(1) NOT NULL COMMENT 'M 目录 C 菜单 F 按钮',
  sort INT NOT NULL DEFAULT 0
) COMMENT '菜单';

CREATE TABLE sys_role_menu (
  role_id BIGINT NOT NULL, menu_id BIGINT NOT NULL,
  PRIMARY KEY (role_id, menu_id)
) COMMENT '角色菜单';

CREATE TABLE sys_dict (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  dict_type VARCHAR(32) NOT NULL, dict_code VARCHAR(32) NOT NULL, dict_label VARCHAR(64) NOT NULL,
  sort INT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_dict (dict_type, dict_code)
) COMMENT '字典（场景标签、岗位、题型、驳回原因等）';

CREATE TABLE sys_config (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  config_key VARCHAR(64) NOT NULL UNIQUE COMMENT '如 ai.fault.primary / ai.fault.all',
  config_value VARCHAR(255) NOT NULL,
  remark VARCHAR(255) NULL
) COMMENT '系统参数与故障演示开关';

CREATE TABLE sys_message (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  receiver_id BIGINT NOT NULL, biz_type VARCHAR(32) NOT NULL, biz_id BIGINT NULL,
  title VARCHAR(128) NOT NULL, content VARCHAR(1000) NULL,
  read_flag TINYINT NOT NULL DEFAULT 0,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_msg_receiver (receiver_id, read_flag)
) COMMENT '站内消息';

CREATE TABLE sys_oper_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NULL, module VARCHAR(32) NULL, action VARCHAR(64) NULL,
  request_uri VARCHAR(255) NULL, params_digest VARCHAR(500) NULL,
  result TINYINT NULL, cost_ms INT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) COMMENT '操作日志';

CREATE TABLE score_adjust_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  biz_type VARCHAR(8) NOT NULL COMMENT 'EXAM / DRILL',
  biz_id BIGINT NOT NULL,
  old_score DECIMAL(5,2) NULL, new_score DECIMAL(5,2) NOT NULL,
  reason VARCHAR(255) NOT NULL, operator_id BIGINT NOT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) COMMENT '改分留痕';

-- ========== M4 规章知识库 / M5 AI 出题 ==========
CREATE TABLE kb_document (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  doc_code VARCHAR(16) NOT NULL UNIQUE COMMENT '如 YA01',
  title VARCHAR(128) NOT NULL,
  doc_type VARCHAR(16) NOT NULL COMMENT 'REGULATION / PLAN / STANDARD',
  is_simulated TINYINT NOT NULL DEFAULT 0 COMMENT '1 教学模拟文件',
  file_path VARCHAR(255) NULL,
  parse_status VARCHAR(16) NOT NULL DEFAULT 'UPLOADED' COMMENT 'UPLOADED / PARSING / DONE / FAILED',
  chunk_count INT NOT NULL DEFAULT 0,
  uploaded_by BIGINT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) COMMENT '规章文档';

CREATE TABLE kb_chunk (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  doc_id BIGINT NOT NULL,
  clause_code VARCHAR(32) NOT NULL UNIQUE COMMENT '文档编码+条号，如 YA01-3.2',
  chapter VARCHAR(64) NULL, article_no VARCHAR(16) NULL, page_no INT NULL,
  content TEXT NOT NULL,
  scene_tags VARCHAR(255) NULL,
  embedding BLOB NULL COMMENT 'float32 小端序，1024 维',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_chunk_doc (doc_id),
  FULLTEXT KEY ft_chunk_content (content) WITH PARSER ngram
) COMMENT '规章切片';

CREATE TABLE knowledge_point (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  parent_id BIGINT NOT NULL DEFAULT 0,
  name VARCHAR(64) NOT NULL,
  post_scope VARCHAR(64) NULL,
  sort INT NOT NULL DEFAULT 0
) COMMENT '知识点树';

CREATE TABLE kp_chunk (
  kp_id BIGINT NOT NULL, chunk_id BIGINT NOT NULL,
  PRIMARY KEY (kp_id, chunk_id)
) COMMENT '知识点与规章切片关联';

CREATE TABLE ai_question_task (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  kp_id BIGINT NOT NULL, q_type VARCHAR(8) NOT NULL,
  count TINYINT NOT NULL COMMENT '不超过 10',
  difficulty TINYINT NOT NULL,
  status VARCHAR(8) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / RUNNING / DONE / FAILED',
  progress TINYINT NOT NULL DEFAULT 0,
  generated_count INT NOT NULL DEFAULT 0, passed_count INT NOT NULL DEFAULT 0,
  error_msg VARCHAR(500) NULL, created_by BIGINT NOT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) COMMENT 'AI 出题任务';

-- ========== M6 题库与组卷 ==========
CREATE TABLE question (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  q_type VARCHAR(8) NOT NULL COMMENT 'SINGLE / MULTI / JUDGE / SHORT',
  stem TEXT NOT NULL,
  options JSON NULL COMMENT '[{key,text}]',
  answer VARCHAR(255) NULL,
  analysis TEXT NULL,
  score_points JSON NULL COMMENT '简答题得分要点 [{point,score,keywords[]}]',
  difficulty TINYINT NOT NULL DEFAULT 1 COMMENT '1~3',
  kp_id BIGINT NULL,
  source VARCHAR(8) NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL / IMPORT / AI',
  source_chunk_id BIGINT NULL, source_quote VARCHAR(500) NULL,
  review_status VARCHAR(8) NOT NULL DEFAULT 'APPROVED' COMMENT 'PENDING / APPROVED / REJECTED',
  reject_reason VARCHAR(32) NULL, task_id BIGINT NULL, created_by BIGINT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  deleted TINYINT NOT NULL DEFAULT 0,
  KEY idx_q_pick (kp_id, q_type, difficulty, review_status)
) COMMENT '题目';

CREATE TABLE paper (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  title VARCHAR(128) NOT NULL,
  compose_mode VARCHAR(8) NOT NULL COMMENT 'MANUAL / RANDOM',
  rule_json JSON NULL,
  total_score DECIMAL(5,2) NOT NULL, pass_score DECIMAL(5,2) NOT NULL,
  duration_min INT NOT NULL,
  status VARCHAR(8) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / LOCKED'
) COMMENT '试卷';

CREATE TABLE paper_question (
  paper_id BIGINT NOT NULL, question_id BIGINT NOT NULL,
  score DECIMAL(5,2) NOT NULL, sort_no INT NOT NULL,
  PRIMARY KEY (paper_id, question_id)
) COMMENT '试卷题目';

-- ========== M7 在线考试与阅卷 ==========
CREATE TABLE exam (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  title VARCHAR(128) NOT NULL,
  paper_id BIGINT NOT NULL, plan_id BIGINT NULL,
  start_time DATETIME NOT NULL, end_time DATETIME NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / PUBLISHED / ONGOING / ENDED / SCORE_PUBLISHED',
  pass_score DECIMAL(5,2) NOT NULL,
  max_switch INT NOT NULL DEFAULT 3 COMMENT '切屏上限',
  parent_exam_id BIGINT NULL COMMENT '补考对应的原考试',
  create_by BIGINT NULL
) COMMENT '考试场次';

CREATE TABLE exam_candidate (
  exam_id BIGINT NOT NULL, user_id BIGINT NOT NULL,
  source VARCHAR(8) NOT NULL DEFAULT 'ENROLL' COMMENT 'ENROLL / MAKEUP',
  PRIMARY KEY (exam_id, user_id)
) COMMENT '考生名单';

CREATE TABLE exam_record (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  exam_id BIGINT NOT NULL, user_id BIGINT NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'NOT_STARTED' COMMENT 'NOT_STARTED / ANSWERING / SUBMITTED / REVIEWING / GRADED',
  start_at DATETIME NULL, deadline_at DATETIME NULL, submit_at DATETIME NULL,
  submit_type VARCHAR(8) NULL COMMENT 'MANUAL / AUTO / FORCE',
  switch_count INT NOT NULL DEFAULT 0,
  objective_score DECIMAL(5,2) NULL, subjective_score DECIMAL(5,2) NULL, total_score DECIMAL(5,2) NULL,
  passed TINYINT NULL, published TINYINT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_exam_user (exam_id, user_id),
  KEY idx_er_deadline (status, deadline_at)
) COMMENT '答卷';

CREATE TABLE answer_detail (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  record_id BIGINT NOT NULL, question_id BIGINT NOT NULL,
  sort_no INT NOT NULL, option_order VARCHAR(32) NULL COMMENT '选项乱序映射',
  user_answer TEXT NULL, is_correct TINYINT NULL,
  auto_score DECIMAL(5,2) NULL, ai_score DECIMAL(5,2) NULL, ai_comment JSON NULL,
  final_score DECIMAL(5,2) NULL,
  grade_status VARCHAR(16) NULL COMMENT 'AUTO_DONE / AI_DONE / PENDING_MANUAL / CONFIRMED',
  score_source VARCHAR(16) NULL COMMENT 'AUTO / AI_CONFIRMED / MANUAL / RULE_ESTIMATE',
  reviewer_id BIGINT NULL,
  UNIQUE KEY uk_record_q (record_id, question_id)
) COMMENT '答题明细';

-- ========== M1 AI 情景演练 ==========
CREATE TABLE drill_script (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  title VARCHAR(64) NOT NULL,
  scene_type VARCHAR(32) NOT NULL COMMENT '如 PSD_ENTRAPMENT / STATION_FIRE',
  post_id BIGINT NOT NULL,
  fact_card JSON NOT NULL, rubric JSON NULL,
  pass_score DECIMAL(5,2) NOT NULL DEFAULT 80,
  max_total_turns INT NOT NULL DEFAULT 16,
  version INT NOT NULL DEFAULT 1,
  status VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / PUBLISHED / ARCHIVED',
  create_by BIGINT NULL
) COMMENT '演练剧本';

CREATE TABLE drill_node (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  script_id BIGINT NOT NULL, seq INT NOT NULL,
  title VARCHAR(64) NOT NULL,
  ai_role VARCHAR(16) NOT NULL COMMENT 'PASSENGER / DISPATCHER',
  opening_line VARCHAR(255) NOT NULL,
  key_actions JSON NOT NULL, violations JSON NULL, fallback_options JSON NOT NULL,
  max_turns INT NOT NULL DEFAULT 4,
  UNIQUE KEY uk_script_seq (script_id, seq)
) COMMENT '剧情节点';

CREATE TABLE drill_record (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  script_id BIGINT NOT NULL, script_version INT NOT NULL,
  user_id BIGINT NOT NULL, plan_id BIGINT NULL,
  purpose VARCHAR(8) NOT NULL COMMENT 'PRACTICE / ASSESS',
  mode VARCHAR(4) NOT NULL DEFAULT 'AI' COMMENT 'AI / TREE',
  attempt_no TINYINT NOT NULL DEFAULT 1,
  status VARCHAR(16) NOT NULL DEFAULT 'RUNNING' COMMENT 'RUNNING / SCORING / SCORED / CONFIRMED / ABORTED',
  rule_score DECIMAL(5,2) NULL, ai_score DECIMAL(5,2) NULL,
  ai_score_status VARCHAR(8) NULL COMMENT 'PENDING / DONE / MANUAL',
  extra_deduction DECIMAL(5,2) NULL, final_score DECIMAL(5,2) NULL,
  dimension_scores JSON NULL, deductions JSON NULL,
  fallback_node_seq INT NULL COMMENT '非空表示发生降级',
  confirmed_by BIGINT NULL, confirmed_at DATETIME NULL,
  start_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, end_at DATETIME NULL,
  KEY idx_dr_user_plan (user_id, plan_id, purpose)
) COMMENT '演练记录';

CREATE TABLE drill_message (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  record_id BIGINT NOT NULL, node_seq INT NOT NULL, turn_no INT NOT NULL,
  speaker VARCHAR(16) NOT NULL COMMENT 'STUDENT / PASSENGER / DISPATCHER / SYSTEM',
  content VARCHAR(1000) NOT NULL,
  hit_actions JSON NULL, latency_ms INT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_dm_record (record_id, turn_no)
) COMMENT '演练对话';

CREATE TABLE drill_action_result (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  record_id BIGINT NOT NULL, action_code VARCHAR(16) NOT NULL,
  hit TINYINT NOT NULL, hit_turn INT NULL, score DECIMAL(5,2) NULL,
  UNIQUE KEY uk_record_action (record_id, action_code)
) COMMENT '关键动作完成情况';

-- ========== M2 培训计划与资格证 ==========
CREATE TABLE training_plan (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  title VARCHAR(128) NOT NULL, post_id BIGINT NOT NULL,
  enroll_start DATETIME NOT NULL, enroll_end DATETIME NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / ENROLLING / IN_PROGRESS / FINISHED',
  create_by BIGINT NULL
) COMMENT '培训计划';

CREATE TABLE plan_drill_script (
  plan_id BIGINT NOT NULL, script_id BIGINT NOT NULL,
  purpose VARCHAR(8) NOT NULL COMMENT 'ASSESS / PRACTICE，每计划仅 1 个 ASSESS',
  PRIMARY KEY (plan_id, script_id)
) COMMENT '计划剧本';

CREATE TABLE training_enroll (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  plan_id BIGINT NOT NULL, user_id BIGINT NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / CANCELLED',
  approver_id BIGINT NULL, reject_reason VARCHAR(255) NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_plan_user (plan_id, user_id)
) COMMENT '培训报名';

CREATE TABLE certificate (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  cert_no VARCHAR(32) NOT NULL UNIQUE COMMENT '岗位编码-年份-流水号',
  user_id BIGINT NOT NULL, post_id BIGINT NOT NULL, plan_id BIGINT NOT NULL,
  exam_record_id BIGINT NOT NULL, drill_record_id BIGINT NOT NULL,
  issue_date DATE NOT NULL, expire_date DATE NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'VALID' COMMENT 'VALID / EXPIRING / EXPIRED / REVOKED',
  revoke_reason VARCHAR(255) NULL,
  KEY idx_cert_expire (status, expire_date),
  KEY idx_cert_user (user_id)
) COMMENT '岗位资格证';

-- ========== M8 AI 调用网关 ==========
CREATE TABLE ai_prompt_template (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  scene_code VARCHAR(16) NOT NULL COMMENT 'DRILL_ACTION / DRILL_ROLE / DRILL_SCORE / KB_QA / QGEN / GRADE_SUBJ',
  version INT NOT NULL DEFAULT 1,
  system_prompt TEXT NOT NULL, user_template TEXT NOT NULL,
  temperature DECIMAL(3,2) NOT NULL,
  active TINYINT NOT NULL DEFAULT 1,
  UNIQUE KEY uk_scene_ver (scene_code, version)
) COMMENT '提示词模板';

CREATE TABLE ai_call_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  scene_code VARCHAR(16) NOT NULL, user_id BIGINT NULL,
  provider VARCHAR(16) NOT NULL COMMENT 'deepseek / bailian',
  model VARCHAR(32) NOT NULL,
  prompt_tokens INT NULL, completion_tokens INT NULL, latency_ms INT NULL,
  status VARCHAR(8) NOT NULL COMMENT 'SUCCESS / FALLBACK / FAILED',
  fallback_level TINYINT NOT NULL DEFAULT 0,
  request_digest VARCHAR(500) NULL, response_digest VARCHAR(500) NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_log_scene_time (scene_code, create_time)
) COMMENT 'AI 调用日志';

-- 初始化：岗位、角色、故障开关
INSERT INTO sys_post (id, post_code, post_name) VALUES (1,'STATION_AGENT','站务员'),(2,'TRAFFIC_DUTY','行车值班员'),(3,'STATION_MASTER','值班站长');
INSERT INTO sys_role (id, role_code, role_name, data_scope) VALUES
 (1,'ADMIN','系统管理员','ALL'),(2,'TRAIN_ADMIN','培训管理员','ALL'),(3,'INSTRUCTOR','教员','ALL'),
 (4,'STUDENT','学员','SELF'),(5,'DEPT_LEADER','部门主管','DEPT');
INSERT INTO sys_config (config_key, config_value, remark) VALUES
 ('ai.fault.primary','false','模拟 DeepSeek 主模型故障'),('ai.fault.all','false','模拟全部模型故障');


-- ==================== 第 15 周新增（V1.0） ====================
-- M3：操作日志查询索引
ALTER TABLE sys_oper_log ADD KEY idx_oper_time (create_time), ADD KEY idx_oper_user (user_id), ADD KEY idx_oper_module (module);

-- ========== M6 UC-26 题库练习与错题本 ==========
CREATE TABLE practice_record (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL COMMENT '学员 -> sys_user.id',
  question_id BIGINT NOT NULL COMMENT '-> question.id',
  session_id VARCHAR(32) NULL COMMENT '练习会话号（一次抽题为一组）',
  answer TEXT NULL COMMENT '学员答案，多选为逗号分隔字母，判断为 T/F',
  correct TINYINT NULL COMMENT '1 正确 0 错误；简答题不判对错为 NULL',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_pr_user_time (user_id, create_time),
  KEY idx_pr_user_q (user_id, question_id)
) DEFAULT CHARSET=utf8mb4 COMMENT '题库练习记录（UC-26）';

CREATE TABLE wrong_book (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL COMMENT '学员 -> sys_user.id',
  question_id BIGINT NOT NULL COMMENT '-> question.id',
  wrong_count INT NOT NULL DEFAULT 1 COMMENT '累计答错次数（练习 + 考试）',
  last_wrong_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '最近一次答错时间',
  last_wrong_answer TEXT NULL COMMENT '最近一次的错误答案',
  source VARCHAR(8) NOT NULL DEFAULT 'PRACTICE' COMMENT '最近一次答错来源 EXAM / PRACTICE',
  mastered TINYINT NOT NULL DEFAULT 0 COMMENT '1 已掌握（练习中连续答对 2 次或手动标记）',
  right_streak INT NOT NULL DEFAULT 0 COMMENT '练习中连续答对次数，答错清零',
  removed TINYINT NOT NULL DEFAULT 0 COMMENT '1 学员已移出；再次答错时恢复',
  last_exam_detail_id BIGINT NULL COMMENT '（已弃用，幂等改由 wrong_book_exam_sync 保证）原：已汇入的最新考试答题明细 id',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_wb_user_q (user_id, question_id),
  KEY idx_wb_user_mastered (user_id, mastered)
) DEFAULT CHARSET=utf8mb4 COMMENT '错题本（UC-26）';

-- 考试错题汇入记录：每条答题明细只汇入错题本一次（INSERT IGNORE 成功才累加），不依赖明细 id 顺序，并发安全
CREATE TABLE wrong_book_exam_sync (
  detail_id BIGINT PRIMARY KEY COMMENT '已汇入的答题明细 -> answer_detail.id',
  user_id BIGINT NOT NULL COMMENT '学员 -> sys_user.id',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_wbes_user (user_id)
) DEFAULT CHARSET=utf8mb4 COMMENT '错题本考试错题汇入记录（UC-26）';
-- 旧库升级用：按旧 last_exam_detail_id 补记已汇入的明细，避免首次同步重复累加（新建库时此句不影响任何行）
INSERT IGNORE INTO wrong_book_exam_sync (detail_id, user_id)
SELECT d.id, r.user_id FROM answer_detail d JOIN exam_record r ON d.record_id=r.id JOIN question q ON q.id=d.question_id
JOIN wrong_book w ON w.user_id=r.user_id AND w.question_id=d.question_id
WHERE r.published=1 AND d.is_correct=0 AND q.q_type<>'SHORT' AND w.last_exam_detail_id IS NOT NULL AND d.id<=w.last_exam_detail_id;

-- ========== UC-15 规章问答日志 ==========
CREATE TABLE IF NOT EXISTS kb_qa_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL COMMENT '提问人 -> sys_user.id',
  question VARCHAR(500) NOT NULL COMMENT '问题原文',
  hit TINYINT NOT NULL DEFAULT 0 COMMENT '是否检索到依据（最高相关度达到拒答阈值）1 是 / 0 否',
  refused TINYINT NOT NULL DEFAULT 0 COMMENT '是否拒答 1 是 / 0 否（含模型回答未找到明确规定且无出处）',
  answer_mode VARCHAR(8) NOT NULL COMMENT 'AI 模型回答 / RAW 模型不可用降级展示条款原文 / REFUSE 拒答',
  top_score DECIMAL(5,4) NULL COMMENT '检索最高相关度 0~1',
  top_clause VARCHAR(32) NULL COMMENT '命中最相关条款编码，如 YA01-3.1（拒答时为空）',
  chunk_ids VARCHAR(255) NULL COMMENT '引用的切片 id，逗号分隔',
  feedback TINYINT NULL COMMENT '用户反馈：1 有用 / -1 无用 / NULL 未反馈',
  feedback_time DATETIME NULL COMMENT '反馈时间',
  cost_ms INT NULL COMMENT '检索加生成耗时（毫秒）',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_qalog_time (create_time),
  KEY idx_qalog_user (user_id)
) DEFAULT CHARSET=utf8mb4 COMMENT='规章问答日志';

-- ========== M5 AI 题“修改后通过”标记 ==========
ALTER TABLE question ADD COLUMN review_edited TINYINT NOT NULL DEFAULT 0 COMMENT 'AI 题审核时是否经教员修改后通过：1 是 / 0 否' AFTER reject_reason;

