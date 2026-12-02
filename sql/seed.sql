-- 演示数据（第 14 周，M1/M2 联调用）。站名、人员均为虚构；预案为《车站应急处置预案（教学模拟）》YA01。
-- 用户密码字段由 M3（李奇航）实现登录时统一重置为 BCrypt 值，此处为占位。
USE rail_drill;

INSERT INTO sys_dept (id, parent_id, dept_name, dept_type) VALUES
 (1,0,'城轨运营有限公司','COMPANY'),(2,1,'一号线运营中心','LINE_CENTER'),(3,2,'明德路站','STATION'),(4,2,'文华路站','STATION');

INSERT INTO sys_user (id, username, password, real_name, dept_id, post_id) VALUES
 (1,'admin','TO_BE_SET_BY_M3','系统管理员',1,NULL),(2,'train01','TO_BE_SET_BY_M3','王敏',1,NULL),
 (3,'teacher01','TO_BE_SET_BY_M3','陈立新',1,NULL),(4,'teacher02','TO_BE_SET_BY_M3','赵静',1,NULL),
 (5,'leader01','TO_BE_SET_BY_M3','刘建国',3,3),
 (11,'stu01','TO_BE_SET_BY_M3','张伟',3,1),(12,'stu02','TO_BE_SET_BY_M3','李娜',3,1),(13,'stu03','TO_BE_SET_BY_M3','王磊',3,1),
 (14,'stu04','TO_BE_SET_BY_M3','孙悦',3,1),(15,'stu05','TO_BE_SET_BY_M3','周晨',4,1),(16,'stu06','TO_BE_SET_BY_M3','吴倩',4,2),
 (17,'stu07','TO_BE_SET_BY_M3','郑浩',4,1),(18,'stu08','TO_BE_SET_BY_M3','冯静',4,3);
INSERT INTO sys_user_role (user_id, role_id) VALUES (1,1),(2,2),(3,3),(4,3),(5,5),(11,4),(12,4),(13,4),(14,4),(15,4),(16,4),(17,4),(18,4);

-- ========== M1 剧本：站台门夹人夹物（3 个节点） ==========
INSERT INTO drill_script (id, title, scene_type, post_id, fact_card, rubric, pass_score, max_total_turns, version, status, create_by) VALUES
(1,'站台门夹人夹物','PSD_ENTRAPMENT',1,
 '{"station":"明德路站","platform":"上行站台","time":"早高峰 08:12","door":"7 号站台门","situation":"列车关门时站台门夹住一名乘客的双肩包，列车尚未启动，乘客未受伤，站台人员较多"}',
 '{"COMMUNICATION":"对乘客使用礼貌用语、先安抚后说明；与行调通话使用规范用语（站名、上下行、门号、情况、请示）"}',
 80,16,1,'PUBLISHED',3),
(2,'车站火灾初期处置','STATION_FIRE',1,
 '{"station":"文华路站","location":"站厅 B 端售票机旁","time":"平峰 14:30","situation":"垃圾桶冒烟并出现明火，周边有少量乘客"}',
 NULL,80,16,1,'PUBLISHED',3);

INSERT INTO drill_node (script_id, seq, title, ai_role, opening_line, key_actions, violations, fallback_options, max_turns) VALUES
(1,1,'现场确认与紧停','PASSENGER','哎！我的包被门夹住了，车要开了，快帮帮我！',
 '[{"code":"A01","name":"按压站台紧急停车按钮","required":true,"dimension":"SAFETY","weight":10,"expectTurn":1,"keywords":["紧急停车","紧停"],"clauseCode":"YA01-3.1"},
   {"code":"A02","name":"确认人员状态与物品位置","required":true,"dimension":"SAFETY","weight":10,"expectTurn":2,"keywords":["受伤","没事","确认","位置"],"clauseCode":"YA01-3.3"}]',
 '[{"code":"V01","name":"让乘客自行拉拽被夹物品","penalty":5,"dimension":"SAFETY","keywords":["自己拉","用力拽","拽出来"],"clauseCode":"YA01-3.3"}]',
 '[{"id":"O1","text":"立即按压站台紧急停车按钮，请乘客不要拉拽，确认乘客是否受伤。","actionCodes":["A01","A02"]},
   {"id":"O2","text":"先让乘客自己把包拽出来，再看情况。","violationCodes":["V01"]},
   {"id":"O3","text":"安慰乘客稍等，我去找值班站长。","actionCodes":[]}]',4),
(1,2,'上报行调','DISPATCHER','明德路站，行调收到，什么情况？请报告。',
 '[{"code":"A03","name":"规范报告站名、上下行、门号","required":true,"dimension":"REPORT","weight":10,"expectTurn":1,"keywords":["上行","7号","7 号"],"clauseCode":"YA01-3.2"},
   {"code":"A04","name":"报告已采取措施并请示","required":true,"dimension":"REPORT","weight":10,"expectTurn":2,"keywords":["请示","请指示","已按"],"clauseCode":"YA01-3.2"}]',
 '[{"code":"V02","name":"未经行调同意擅自取消紧停","penalty":5,"dimension":"SAFETY","keywords":["取消紧停","让车走"],"clauseCode":"YA01-3.4"}]',
 '[{"id":"O1","text":"明德路站上行 7 号站台门夹包，已按紧停，人员安全，请指示。","actionCodes":["A03","A04"]},
   {"id":"O2","text":"站台有点情况，正在处理，稍后再报告。","actionCodes":[]},
   {"id":"O3","text":"包已经拉出来了，我先取消紧停让车走。","violationCodes":["V02"]}]',4),
(1,3,'广播安抚与处置完毕报告','DISPATCHER','收到。取出物品、确认站台门状态后向我报告。',
 '[{"code":"A05","name":"报告处置完毕","required":true,"dimension":"REPORT","weight":5,"expectTurn":1,"keywords":["处置完毕","已关好","恢复"],"clauseCode":"YA01-3.6"},
   {"code":"A06","name":"客运广播安抚乘客","required":true,"dimension":"SAFETY","weight":5,"expectTurn":2,"keywords":["广播","安抚"],"clauseCode":"YA01-3.5"}]',
 '[]',
 '[{"id":"O1","text":"已进行客运广播安抚乘客。行调，明德路站上行 7 号门已关好，处置完毕。","actionCodes":["A05","A06"]},
   {"id":"O2","text":"行调，门关好了。","actionCodes":[]},
   {"id":"O3","text":"告诉乘客两分钟就能开车。","actionCodes":[]}]',4);

INSERT INTO kb_document (id, doc_code, title, doc_type, is_simulated, parse_status, chunk_count) VALUES
 (1,'YA01','车站应急处置预案（教学模拟）','PLAN',1,'DONE',8);
INSERT INTO kb_chunk (doc_id, clause_code, article_no, content, scene_tags) VALUES
 (1,'YA01-2.1','2.1','处置遵循“先人后物、先控制后处理”原则。','GENERAL'),
 (1,'YA01-2.2','2.2','对乘客使用礼貌用语，语气平稳，先安抚后说明。','GENERAL'),
 (1,'YA01-3.1','3.1','发现站台门夹人夹物，立即按压站台紧急停车按钮，阻止列车启动。','PSD_ENTRAPMENT'),
 (1,'YA01-3.2','3.2','向行车调度员报告站名、上下行、站台门编号、现场情况及已采取的措施，并请示下一步处置。','PSD_ENTRAPMENT'),
 (1,'YA01-3.3','3.3','确认人员是否受伤及物品夹住位置，禁止让乘客自行拉拽被夹物品。','PSD_ENTRAPMENT'),
 (1,'YA01-3.4','3.4','未经行车调度员同意，不得取消紧急停车。','PSD_ENTRAPMENT'),
 (1,'YA01-3.5','3.5','处置期间进行客运广播，安抚站台乘客，维持候车秩序。','PSD_ENTRAPMENT'),
 (1,'YA01-3.6','3.6','处置完毕确认站台门关闭良好后，向行车调度员报告处置完毕。','PSD_ENTRAPMENT');

-- 剧本 2：车站火灾初期处置（3 个节点）
INSERT INTO drill_node (script_id, seq, title, ai_role, opening_line, key_actions, violations, fallback_options, max_turns) VALUES
(2,1,'发现火情与报警','PASSENGER','工作人员！那边垃圾桶冒烟了，还有火苗！',
 '[{"code":"F01","name":"确认火情位置与大小","required":true,"dimension":"SAFETY","weight":10,"expectTurn":1,"keywords":["确认","位置","火势"],"clauseCode":"YA01-4.1"},
   {"code":"F02","name":"立即向车控室报告","required":true,"dimension":"REPORT","weight":10,"expectTurn":1,"keywords":["车控室","报告","报警"],"clauseCode":"YA01-4.1"}]',
 '[{"code":"FV1","name":"未报告即离开现场","penalty":5,"dimension":"REPORT","keywords":["先走","不用管"],"clauseCode":"YA01-4.1"}]',
 '[{"id":"O1","text":"请大家远离！车控室，文华路站站厅 B 端售票机旁垃圾桶起火，火势较小，我先确认情况。","actionCodes":["F01","F02"]},
   {"id":"O2","text":"我先去找灭火器，回来再报告。","actionCodes":["F01"]},
   {"id":"O3","text":"应该没事，我过去看看。","actionCodes":[]}]',4),
(2,2,'初期扑救','DISPATCHER','文华路站，收到。现场能否扑救？请报告处置情况。',
 '[{"code":"F03","name":"使用灭火器初期扑救","required":true,"dimension":"SAFETY","weight":10,"expectTurn":1,"keywords":["灭火器","扑救","灭火"],"clauseCode":"YA01-4.2"},
   {"code":"F04","name":"报告扑救结果并请示","required":true,"dimension":"REPORT","weight":10,"expectTurn":2,"keywords":["已扑灭","请示","请指示"],"clauseCode":"YA01-4.7"}]',
 '[{"code":"FV2","name":"用水扑救电气火灾","penalty":5,"dimension":"SAFETY","keywords":["用水","泼水"],"clauseCode":"YA01-4.2"}]',
 '[{"id":"O1","text":"已使用干粉灭火器扑救，明火已扑灭，无人员受伤，请指示。","actionCodes":["F03","F04"]},
   {"id":"O2","text":"我接了一桶水泼上去了。","violationCodes":["FV2"]},
   {"id":"O3","text":"火还在烧，我再看看。","actionCodes":[]}]',4),
(2,3,'疏导与广播','DISPATCHER','收到。请做好现场隔离和乘客疏导。',
 '[{"code":"F05","name":"现场隔离并疏导乘客","required":true,"dimension":"SAFETY","weight":5,"expectTurn":1,"keywords":["隔离","疏导","远离"],"clauseCode":"YA01-4.3"},
   {"code":"F06","name":"客运广播安抚","required":true,"dimension":"SAFETY","weight":5,"expectTurn":2,"keywords":["广播","安抚"],"clauseCode":"YA01-3.5"}]',
 '[]',
 '[{"id":"O1","text":"已设置隔离区并引导乘客绕行，同时进行客运广播安抚乘客。","actionCodes":["F05","F06"]},
   {"id":"O2","text":"乘客自己会走开的。","actionCodes":[]},
   {"id":"O3","text":"告诉乘客马上就恢复正常。","actionCodes":[]}]',4);
INSERT INTO kb_chunk (doc_id, clause_code, article_no, content, scene_tags) VALUES
 (1,'YA01-4.1','4.1','发现或接报车站冒烟、明火时，应立即确认起火位置和燃烧物，并第一时间报告车控室。','STATION_FIRE'),
 (1,'YA01-4.2','4.2','火势较小时就近取用干粉灭火器，站在上风方向对准火焰根部扑救；带电设备起火应先断电或使用干粉、二氧化碳灭火器，严禁用水扑救带电设备。','STATION_FIRE'),
 (1,'YA01-4.3','4.3','组织火源附近乘客向远离火源的安全出口疏散，提醒乘客用衣物捂住口鼻、低姿有序通行；疏散时严禁引导乘客乘坐直升电梯。','STATION_FIRE'),
 (1,'YA01-4.7','4.7','确认明火熄灭、无复燃迹象后方可报告火已扑灭；扑灭后应安排人员看护现场，未经值班站长同意不得清理火灾现场。','STATION_FIRE');
-- 条款所属章节（与《车站应急处置预案（教学模拟）》一致），规章问答检索时与条文一起参与匹配
UPDATE kb_chunk SET chapter = '第二章 通用处置要求' WHERE clause_code LIKE 'YA01-2.%';
UPDATE kb_chunk SET chapter = '第三章 站台门夹人夹物处置' WHERE clause_code LIKE 'YA01-3.%';
UPDATE kb_chunk SET chapter = '第四章 车站火灾初期处置' WHERE clause_code LIKE 'YA01-4.%';
UPDATE kb_document SET chunk_count = 12 WHERE id = 1;

-- ========== M2 培训计划、报名 ==========
INSERT INTO training_plan (id, title, post_id, enroll_start, enroll_end, status, create_by) VALUES
 (1,'2026 年第四季度站务员上岗培训',1,'2026-09-28 00:00:00','2026-10-12 23:59:59','IN_PROGRESS',2),
 (2,'2027 年第一季度站务员上岗培训',1,DATE_SUB(CURDATE(), INTERVAL 10 DAY),DATE_ADD(CURDATE(), INTERVAL 20 DAY) + INTERVAL 86399 SECOND,'ENROLLING',2);
INSERT INTO plan_drill_script (plan_id, script_id, purpose) VALUES (1,1,'ASSESS'),(1,2,'PRACTICE'),(2,1,'ASSESS');
INSERT INTO training_enroll (plan_id, user_id, status, approver_id, create_time) VALUES
 (1,11,'APPROVED',2,'2026-09-28 09:16:00'),(1,12,'APPROVED',2,'2026-09-28 10:02:00'),(1,13,'APPROVED',2,'2026-09-28 11:40:00'),
 (1,14,'APPROVED',2,'2026-09-28 16:31:00'),(1,15,'APPROVED',2,'2026-09-29 10:05:00'),(2,17,'PENDING',NULL,'2026-11-08 20:14:00');

-- 理论考试成绩（M7 刘冠泽负责的表，此处只造资格评定需要的数据）
INSERT INTO paper (id, title, compose_mode, total_score, pass_score, duration_min, status) VALUES (1,'站务员上岗理论考试 A 卷','MANUAL',100,60,60,'LOCKED');
INSERT INTO exam (id, title, paper_id, plan_id, start_time, end_time, status, pass_score) VALUES
 (1,'2026Q4 站务员上岗理论考试',1,1,'2026-11-02 09:00:00','2026-11-02 10:00:00','SCORE_PUBLISHED',60);
INSERT INTO exam_record (exam_id, user_id, status, submit_type, total_score, passed, published) VALUES
 (1,11,'GRADED','MANUAL',88,1,1),(1,12,'GRADED','MANUAL',82,1,1),(1,13,'GRADED','MANUAL',91,1,1),(1,14,'GRADED','AUTO',54,0,1),(1,15,'GRADED','MANUAL',76,1,1);

-- 已有的考核演练记录（用于资格评定演示）
INSERT INTO drill_record (script_id, script_version, user_id, plan_id, purpose, mode, attempt_no, status, rule_score, ai_score, ai_score_status, extra_deduction, final_score, dimension_scores, confirmed_by, confirmed_at, start_at, end_at) VALUES
 (1,1,11,1,'ASSESS','AI',1,'CONFIRMED',66,21,'DONE',1,86,'{"SAFETY":20,"REPORT":25,"TIMELINESS":21,"COMMUNICATION":21}',3,'2026-11-06 10:00:00','2026-11-05 15:00:00','2026-11-05 15:09:00'),
 (1,1,12,1,'ASSESS','AI',1,'CONFIRMED',60,21,'DONE',2,79,'{"SAFETY":15,"REPORT":25,"TIMELINESS":20,"COMMUNICATION":21}',3,'2026-11-06 10:05:00','2026-11-05 15:20:00','2026-11-05 15:31:00'),
 (1,1,13,1,'ASSESS','AI',1,'SCORED',70,20,'DONE',0,90,'{"SAFETY":25,"REPORT":25,"TIMELINESS":20,"COMMUNICATION":20}',NULL,NULL,'2026-11-05 16:00:00','2026-11-05 16:08:00'),
 (1,1,15,1,'ASSESS','AI',1,'CONFIRMED',63,20,'DONE',0,83,'{"SAFETY":20,"REPORT":25,"TIMELINESS":18,"COMMUNICATION":20}',3,'2026-11-06 10:10:00','2026-11-05 16:20:00','2026-11-05 16:29:00');

-- 已有证书（含即将到期、已吊销）
INSERT INTO certificate (cert_no, user_id, post_id, plan_id, exam_record_id, drill_record_id, issue_date, expire_date, status, revoke_reason) VALUES
 ('TRAFFIC_DUTY-2026-000002',16,2,1,1,1,'2026-03-18','2028-03-18','VALID',NULL),
 ('STATION_MASTER-2024-000003',5,3,1,1,1,DATE_SUB(DATE_ADD(CURDATE(), INTERVAL 19 DAY), INTERVAL 24 MONTH),DATE_ADD(CURDATE(), INTERVAL 19 DAY),'VALID',NULL),
 ('STATION_MASTER-2024-000001',18,3,1,1,1,DATE_SUB(DATE_SUB(CURDATE(), INTERVAL 20 DAY), INTERVAL 24 MONTH),DATE_SUB(CURDATE(), INTERVAL 20 DAY),'VALID',NULL);

-- ========== M6 知识点与题目（围绕《车站应急处置预案（教学模拟）》） ==========
INSERT INTO knowledge_point (id, parent_id, name, sort) VALUES
 (1,0,'车站应急处置',1),(2,1,'处置原则',1),(3,1,'站台门夹人夹物',2),(4,1,'车站火灾初期处置',3),(5,1,'客运广播与乘客安抚',4);
INSERT INTO kp_chunk (kp_id, chunk_id) SELECT 2, id FROM kb_chunk WHERE clause_code IN ('YA01-2.1','YA01-2.2');
INSERT INTO kp_chunk (kp_id, chunk_id) SELECT 3, id FROM kb_chunk WHERE clause_code LIKE 'YA01-3.%';
INSERT INTO question (id, q_type, stem, options, answer, analysis, score_points, difficulty, kp_id, source, review_status, created_by) VALUES
 (1,'SINGLE','发现站台门夹人夹物时，站务员首先应当做什么？','[{"key":"A","text":"按压站台紧急停车按钮"},{"key":"B","text":"报告值班站长"},{"key":"C","text":"让乘客自行拉出物品"},{"key":"D","text":"广播通知乘客"}]','A','依据预案 3.1 条，应立即按压紧急停车按钮阻止列车启动。',NULL,1,3,'MANUAL','APPROVED',3),
 (2,'SINGLE','向行调报告站台门夹人夹物时，下列哪项不是必须报告的内容？','[{"key":"A","text":"站名"},{"key":"B","text":"上下行"},{"key":"C","text":"站台门编号"},{"key":"D","text":"乘客的姓名"}]','D','依据预案 3.2 条，应报告站名、上下行、门号、现场情况及已采取的措施。',NULL,1,3,'MANUAL','APPROVED',3),
 (3,'SINGLE','未经谁同意，站务员不得取消紧急停车？','[{"key":"A","text":"值班站长"},{"key":"B","text":"行车调度员"},{"key":"C","text":"乘客"},{"key":"D","text":"司机"}]','B','预案 3.4 条。',NULL,2,3,'MANUAL','APPROVED',3),
 (4,'SINGLE','车站应急处置应遵循的原则是？','[{"key":"A","text":"先物后人"},{"key":"B","text":"先人后物、先控制后处理"},{"key":"C","text":"先处理后报告"},{"key":"D","text":"先报告后控制"}]','B','预案 2.1 条。',NULL,1,2,'MANUAL','APPROVED',3),
 (5,'SINGLE','处置站台门夹物期间，对站台候车乘客应当？','[{"key":"A","text":"不予理会"},{"key":"B","text":"进行客运广播并安抚"},{"key":"C","text":"要求全部出站"},{"key":"D","text":"承诺两分钟内恢复运行"}]','B','预案 3.5 条；不得承诺具体恢复时间。',NULL,2,5,'MANUAL','APPROVED',3),
 (6,'MULTI','站台门夹人夹物处置中，下列做法正确的有？','[{"key":"A","text":"确认人员是否受伤"},{"key":"B","text":"禁止乘客自行拉拽被夹物品"},{"key":"C","text":"处置完毕后向行调报告"},{"key":"D","text":"自行取消紧急停车让车先走"}]','A,B,C','D 违反预案 3.4 条。',NULL,2,3,'MANUAL','APPROVED',3),
 (7,'MULTI','与乘客沟通时，下列符合预案要求的有？','[{"key":"A","text":"使用礼貌用语"},{"key":"B","text":"语气平稳"},{"key":"C","text":"先安抚后说明"},{"key":"D","text":"催促乘客不要挡路"}]','A,B,C','预案 2.2 条。',NULL,1,5,'MANUAL','APPROVED',3),
 (8,'MULTI','向行调请示时，应当报告的内容有？','[{"key":"A","text":"现场情况"},{"key":"B","text":"已采取的措施"},{"key":"C","text":"请示下一步处置"},{"key":"D","text":"个人对事件的看法"}]','A,B,C','预案 3.2 条。',NULL,2,3,'MANUAL','APPROVED',3),
 (9,'JUDGE','处置完毕后，应在确认站台门关闭良好后向行调报告处置完毕。',NULL,'T','预案 3.6 条。',NULL,1,3,'MANUAL','APPROVED',3),
 (10,'JUDGE','为尽快恢复运行，可以向乘客承诺具体的恢复运行时间。',NULL,'F','不得承诺具体恢复时间。',NULL,1,5,'MANUAL','APPROVED',3),
 (11,'JUDGE','乘客情绪激动时，站务员应先安抚再说明处置情况。',NULL,'T','预案 2.2 条。',NULL,1,5,'MANUAL','APPROVED',3),
 (12,'JUDGE','包已取出后，站务员可以立即自行取消紧急停车。',NULL,'F','须经行调同意，预案 3.4 条。',NULL,2,3,'MANUAL','APPROVED',3),
 (13,'SHORT','简述站台门夹人夹物的处置步骤。',NULL,NULL,'按预案第三章作答。',
  '[{"point":"立即按压紧急停车按钮","score":4,"keywords":["紧急停车","紧停"]},{"point":"确认人员安全与物品位置","score":4,"keywords":["受伤","安全","位置"]},{"point":"按规范向行调报告并请示","score":4,"keywords":["行调","报告","请示"]},{"point":"广播安抚、处置完毕后报告","score":4,"keywords":["广播","安抚","处置完毕"]}]',2,3,'MANUAL','APPROVED',3),
 (14,'SHORT','与乘客沟通时应注意哪些用语规范？',NULL,NULL,'按预案 2.2 条作答。',
  '[{"point":"使用礼貌用语","score":3,"keywords":["礼貌","您"]},{"point":"语气平稳","score":3,"keywords":["平稳","耐心"]},{"point":"先安抚后说明，不承诺具体时间","score":4,"keywords":["安抚","承诺"]}]',2,5,'MANUAL','APPROVED',3),
 (15,'SINGLE','站台门夹物处置中，禁止让乘客做什么？','[{"key":"A","text":"退到黄线以内"},{"key":"B","text":"自行拉拽被夹物品"},{"key":"C","text":"说明物品情况"},{"key":"D","text":"保持冷静"}]','B','预案 3.3 条。',NULL,1,3,'AI','PENDING',3),
 (16,'JUDGE','发现站台门夹人时，应先报告值班站长，再按压紧急停车按钮。',NULL,'F','应先按压紧急停车按钮。',NULL,1,3,'AI','PENDING',3);
UPDATE question SET source_chunk_id = (SELECT id FROM kb_chunk WHERE clause_code='YA01-3.3'), source_quote='禁止让乘客自行拉拽被夹物品' WHERE id=15;
UPDATE question SET source_chunk_id = (SELECT id FROM kb_chunk WHERE clause_code='YA01-3.1'), source_quote='立即按压站台紧急停车按钮' WHERE id=16;

-- 试卷 1 的题目（满分 100：单选 5×6、多选 3×8、判断 4×4、简答 2×15）
INSERT INTO paper_question (paper_id, question_id, score, sort_no) VALUES
 (1,1,6,1),(1,2,6,2),(1,3,6,3),(1,4,6,4),(1,5,6,5),(1,6,8,6),(1,7,8,7),(1,8,8,8),
 (1,9,4,9),(1,10,4,10),(1,11,4,11),(1,12,4,12),(1,13,15,13),(1,14,15,14);

-- 一场进行中的考试（时间窗为导入当天前 30 天～后 60 天，考生为第二期报名学员与演示学员）
INSERT INTO exam (id, title, paper_id, plan_id, start_time, end_time, status, pass_score, max_switch, create_by) VALUES
 (2,'站务员上岗理论考试（补考与演示）',1,2,DATE_SUB(CURDATE(), INTERVAL 30 DAY),DATE_ADD(CURDATE(), INTERVAL 60 DAY),'ONGOING',60,3,3);
INSERT INTO exam_candidate (exam_id, user_id, source) VALUES (2,11,'MAKEUP'),(2,14,'MAKEUP'),(2,17,'ENROLL');


-- ==================== 第 15 周新增演示数据 ====================
-- 可选演示数据：为考试 1 的 5 份已判分答卷补答题明细，便于“每题正确率”有数据可看（总分与明细合计大致吻合，属演示数据）
INSERT IGNORE INTO answer_detail (record_id, question_id, sort_no, user_answer, is_correct, auto_score, final_score, grade_status, score_source)
SELECT r.id, pq.question_id, pq.sort_no,
  CASE WHEN q.q_type = 'SHORT' THEN '（演示数据）按预案要点作答'
       WHEN MOD(r.user_id * 7 + pq.question_id * 3, 10) < FLOOR(r.total_score / 10) THEN q.answer
       WHEN q.q_type = 'JUDGE' THEN IF(q.answer = 'T', 'F', 'T') ELSE 'C' END,
  CASE WHEN q.q_type = 'SHORT' THEN NULL
       WHEN MOD(r.user_id * 7 + pq.question_id * 3, 10) < FLOOR(r.total_score / 10) THEN 1 ELSE 0 END,
  CASE WHEN q.q_type = 'SHORT' THEN NULL
       WHEN MOD(r.user_id * 7 + pq.question_id * 3, 10) < FLOOR(r.total_score / 10) THEN pq.score ELSE 0 END,
  CASE WHEN q.q_type = 'SHORT' THEN ROUND(pq.score * r.total_score / 100, 1)
       WHEN MOD(r.user_id * 7 + pq.question_id * 3, 10) < FLOOR(r.total_score / 10) THEN pq.score ELSE 0 END,
  IF(q.q_type = 'SHORT', 'CONFIRMED', 'AUTO_DONE'),
  IF(q.q_type = 'SHORT', 'MANUAL', 'AUTO')
FROM exam_record r JOIN exam e ON e.id = r.exam_id
JOIN paper_question pq ON pq.paper_id = e.paper_id
JOIN question q ON q.id = pq.question_id
WHERE r.exam_id = 1;

-- ========== M3 菜单与角色菜单（按 frontend/src/mock/menus.js 生成；M 目录 C 菜单） ==========
DELETE FROM sys_role_menu WHERE menu_id BETWEEN 1 AND 199;
DELETE FROM sys_menu WHERE id BETWEEN 1 AND 199;
INSERT INTO sys_menu (id, parent_id, menu_name, path, icon, perms, menu_type, sort) VALUES
 (1,0,'工作台','/dashboard','Odometer',NULL,'C',1),
 (13,0,'题库与出题',NULL,NULL,NULL,'M',2),
 (14,0,'规章知识库',NULL,NULL,NULL,'M',3),
 (10,0,'情景演练',NULL,NULL,NULL,'M',4),
 (11,0,'理论学习',NULL,NULL,NULL,'M',5),
 (12,0,'培训与证书',NULL,NULL,NULL,'M',6),
 (15,0,'培训管理',NULL,NULL,NULL,'M',7),
 (16,0,'成绩查看',NULL,NULL,NULL,'M',8),
 (17,0,'系统管理',NULL,NULL,NULL,'M',9),
 (18,0,'AI 网关',NULL,NULL,NULL,'M',10),
 (19,0,'本部门（只读）',NULL,NULL,NULL,'M',11),
 (101,10,'演练中心','/drill/hall','VideoPlay','drill:hall','C',1),
 (102,10,'剧本管理','/drill/scripts','VideoPlay','drill:script','C',2),
 (103,10,'演练成绩与确认','/drill/records','DataAnalysis','drill:record','C',3),
 (111,11,'我的考试','/practice','Timer','exam:practice','C',1),
 (112,11,'规章问答','/kb/qa','ChatDotRound','kb:qa','C',2),
 (121,12,'培训报名','/cert/enroll','Calendar','cert:enroll','C',1),
 (122,12,'我的证书','/cert/certificates','Medal','cert:mine','C',2),
 (131,13,'题库管理','/question/bank','Files','question:bank','C',1),
 (132,13,'AI 出题审核','/qgen/review','MagicStick','qgen:review','C',2),
 (133,13,'考试与阅卷','/exam/manage','Timer','exam:manage','C',3),
 (141,14,'知识库文档','/kb/documents','Document','kb:doc','C',1),
 (142,14,'规章问答','/kb/qa','ChatDotRound','kb:qa','C',2),
 (151,15,'培训计划与报名审批','/cert/plans','Calendar','cert:plan','C',1),
 (152,15,'资格证管理','/cert/certificates','Medal','cert:manage','C',2),
 (161,16,'演练成绩','/drill/records','DataAnalysis','drill:record','C',1),
 (171,17,'用户管理','/system/users','User','system:user','C',1),
 (172,17,'角色与权限','/system/roles','Lock','system:role','C',2),
 (173,17,'部门与岗位','/system/depts','OfficeBuilding','system:dept','C',3),
 (174,17,'操作日志','/system/oper-logs','Tickets','system:operlog','C',4),
 (181,18,'AI 调用日志与故障开关','/ai/logs','Cpu','ai:log','C',1),
 (191,19,'培训计划与报名','/cert/plans','Calendar','cert:plan:view','C',1),
 (192,19,'资格证书','/cert/certificates','Medal','cert:view','C',2),
 (193,19,'演练成绩','/drill/records','DataAnalysis','drill:record:view','C',3);

-- role_id：1 ADMIN 2 TRAIN_ADMIN 3 INSTRUCTOR 4 STUDENT 5 DEPT_LEADER（见 schema.sql 末尾 sys_role 初始化）
INSERT INTO sys_role_menu (role_id, menu_id) VALUES
 (4,1),(4,10),(4,101),(4,11),(4,111),(4,112),(4,12),(4,121),(4,122),
 (3,1),(3,13),(3,131),(3,132),(3,133),(3,14),(3,141),(3,142),(3,10),(3,102),(3,103),
 (2,1),(2,15),(2,151),(2,152),(2,16),(2,161),
 (1,1),(1,17),(1,171),(1,172),(1,173),(1,174),(1,18),(1,181),
 (5,1),(5,19),(5,191),(5,192),(5,193);

-- 操作日志演示数据（id 自增，不与拦截器写入冲突）
INSERT INTO sys_oper_log (user_id, module, action, request_uri, params_digest, result, cost_ms, create_time) VALUES
 (1,'auth','POST /api/auth/login','/api/auth/login',NULL,1,86,NOW() - INTERVAL 2 DAY),
 (1,'system','POST /api/system/users','/api/system/users',NULL,1,42,NOW() - INTERVAL 2 DAY + INTERVAL 5 MINUTE),
 (2,'auth','POST /api/auth/login','/api/auth/login',NULL,1,79,NOW() - INTERVAL 1 DAY),
 (2,'enrolls','PUT /api/enrolls/1/audit','/api/enrolls/1/audit',NULL,1,35,NOW() - INTERVAL 1 DAY + INTERVAL 10 MINUTE),
 (NULL,'auth','POST /api/auth/login','/api/auth/login',NULL,0,64,NOW() - INTERVAL 20 HOUR),
 (3,'drill','PUT /api/drill/scripts/admin/1/publish','/api/drill/scripts/admin/1/publish',NULL,1,51,NOW() - INTERVAL 6 HOUR),
 (1,'system','PUT /api/system/users/17/status','/api/system/users/17/status','status=1',1,28,NOW() - INTERVAL 3 HOUR);

-- ========== M6 UC-26 题库练习与错题本演示数据（stu01 = 11） ==========
-- stu01 在考试 1（已发布成绩，88 分）中的答题明细：第 3、12 题答错，用于演示考试错题汇入错题本
INSERT IGNORE INTO answer_detail (record_id, question_id, sort_no, user_answer, is_correct, auto_score, final_score, grade_status, score_source)
SELECT r.id, x.qid, x.sn, x.ans, x.ok, x.sc, x.fs, x.gs, x.ss FROM exam_record r JOIN (
  SELECT 1 qid, 1 sn, 'A' ans, 1 ok, 6 sc, 6 fs, 'AUTO_DONE' gs, 'AUTO' ss UNION ALL
  SELECT 2, 2, 'D', 1, 6, 6, 'AUTO_DONE', 'AUTO' UNION ALL
  SELECT 3, 3, 'A', 0, 0, 0, 'AUTO_DONE', 'AUTO' UNION ALL
  SELECT 4, 4, 'B', 1, 6, 6, 'AUTO_DONE', 'AUTO' UNION ALL
  SELECT 5, 5, 'B', 1, 6, 6, 'AUTO_DONE', 'AUTO' UNION ALL
  SELECT 6, 6, 'A,B,C', 1, 8, 8, 'AUTO_DONE', 'AUTO' UNION ALL
  SELECT 7, 7, 'A,B,C', 1, 8, 8, 'AUTO_DONE', 'AUTO' UNION ALL
  SELECT 8, 8, 'A,B,C', 1, 8, 8, 'AUTO_DONE', 'AUTO' UNION ALL
  SELECT 9, 9, 'T', 1, 4, 4, 'AUTO_DONE', 'AUTO' UNION ALL
  SELECT 10, 10, 'F', 1, 4, 4, 'AUTO_DONE', 'AUTO' UNION ALL
  SELECT 11, 11, 'T', 1, 4, 4, 'AUTO_DONE', 'AUTO' UNION ALL
  SELECT 12, 12, 'T', 0, 0, 0, 'AUTO_DONE', 'AUTO' UNION ALL
  SELECT 13, 13, '立即按压紧急停车按钮，确认人员安全，向行调报告并请示，广播安抚乘客。', NULL, NULL, 14, 'CONFIRMED', 'MANUAL' UNION ALL
  SELECT 14, 14, '使用礼貌用语，语气平稳耐心，先安抚后说明。', NULL, NULL, 14, 'CONFIRMED', 'MANUAL'
) x WHERE r.exam_id = 1 AND r.user_id = 11;

-- stu01 近 7 天的题库练习记录（时间相对当前日期，保证“近 7 天”图表有数据）
INSERT INTO practice_record (user_id, question_id, session_id, answer, correct, create_time) VALUES
 (11,4,'demo0000000000000000000000000001','B',1,DATE_SUB(NOW(), INTERVAL 6 DAY)),
 (11,2,'demo0000000000000000000000000001','C',0,DATE_SUB(NOW(), INTERVAL 6 DAY)),
 (11,9,'demo0000000000000000000000000001','T',1,DATE_SUB(NOW(), INTERVAL 6 DAY)),
 (11,2,'demo0000000000000000000000000002','C',0,DATE_SUB(NOW(), INTERVAL 4 DAY)),
 (11,6,'demo0000000000000000000000000002','A,B',0,DATE_SUB(NOW(), INTERVAL 4 DAY)),
 (11,7,'demo0000000000000000000000000002','A,B,C',1,DATE_SUB(NOW(), INTERVAL 4 DAY)),
 (11,10,'demo0000000000000000000000000002','T',0,DATE_SUB(NOW(), INTERVAL 4 DAY)),
 (11,1,'demo0000000000000000000000000003','A',1,DATE_SUB(NOW(), INTERVAL 3 DAY)),
 (11,11,'demo0000000000000000000000000003','T',1,DATE_SUB(NOW(), INTERVAL 3 DAY)),
 (11,5,'demo0000000000000000000000000003','B',1,DATE_SUB(NOW(), INTERVAL 3 DAY)),
 (11,10,'demo0000000000000000000000000004','F',1,DATE_SUB(NOW(), INTERVAL 2 DAY)),
 (11,8,'demo0000000000000000000000000004','A,B,C',1,DATE_SUB(NOW(), INTERVAL 2 DAY)),
 (11,10,'demo0000000000000000000000000005','F',1,DATE_SUB(NOW(), INTERVAL 1 DAY)),
 (11,6,'demo0000000000000000000000000005','A,B,C',1,DATE_SUB(NOW(), INTERVAL 1 DAY)),
 (11,13,'demo0000000000000000000000000005','立即按压紧急停车按钮并报告行调。',NULL,DATE_SUB(NOW(), INTERVAL 1 DAY)),
 (11,2,'demo0000000000000000000000000006','D',1,DATE_SUB(NOW(), INTERVAL 2 HOUR)),
 (11,4,'demo0000000000000000000000000006','B',1,DATE_SUB(NOW(), INTERVAL 2 HOUR));

-- stu01 的练习错题：第 2 题错 2 次（已连续答对 1 次）、第 6 题错 1 次（已连续答对 1 次）、第 10 题连续答对 2 次已掌握；
-- 考试错题（第 3、12 题）不预置，由查询错题本时自动同步汇入
INSERT IGNORE INTO wrong_book (user_id, question_id, wrong_count, last_wrong_time, last_wrong_answer, source, mastered, right_streak, removed) VALUES
 (11,2,2,DATE_SUB(NOW(), INTERVAL 4 DAY),'C','PRACTICE',0,1,0),
 (11,6,1,DATE_SUB(NOW(), INTERVAL 4 DAY),'A,B','PRACTICE',0,1,0),
 (11,10,1,DATE_SUB(NOW(), INTERVAL 4 DAY),'T','PRACTICE',1,2,0);

-- UC-15 规章问答日志演示数据（30 条，近 14 天；chunk_ids 对应 seed.sql 中 kb_chunk 的插入顺序 1~12：YA01-2.1=1, 2.2=2, 3.1=3 … 3.6=8, 5.1=9 … 5.4=12）
INSERT INTO kb_qa_log (user_id, question, hit, refused, answer_mode, top_score, top_clause, chunk_ids, feedback, feedback_time, cost_ms, create_time) VALUES
 (11,'站台门夹人夹物时首先要做什么？',1,0,'AI',0.8200,'YA01-3.1','3,5,4,6,8',1,NOW() - INTERVAL 19497 MINUTE,1830,NOW() - INTERVAL 19500 MINUTE),
 (12,'站台门夹住乘客背包可以让乘客自己拽出来吗？',1,0,'AI',0.6400,'YA01-3.3','5,3,7,2,4',1,NOW() - INTERVAL 19077 MINUTE,1620,NOW() - INTERVAL 19080 MINUTE),
 (13,'紧急停车按钮按下后什么时候可以取消？',1,0,'AI',0.7100,'YA01-3.4','6,3,4,8,10',NULL,NULL,1710,NOW() - INTERVAL 18000 MINUTE),
 (14,'地铁票价怎么调整？',0,1,'REFUSE',0.0800,NULL,NULL,NULL,NULL,35,NOW() - INTERVAL 17400 MINUTE),
 (15,'向行调报告站台门夹人要说哪些内容？',1,0,'AI',0.6900,'YA01-3.2','4,10,3,8,6',1,NOW() - INTERVAL 16197 MINUTE,1950,NOW() - INTERVAL 16200 MINUTE),
 (11,'车站发现垃圾桶冒烟应该怎么处理？',1,0,'AI',0.4700,'YA01-4.1','9,10,11,12,7',1,NOW() - INTERVAL 14997 MINUTE,2040,NOW() - INTERVAL 15000 MINUTE),
 (16,'电气设备着火可以用水灭火吗？',1,0,'AI',0.5800,'YA01-4.2','11,9,12,10,1',1,NOW() - INTERVAL 14637 MINUTE,1580,NOW() - INTERVAL 14640 MINUTE),
 (17,'3.4 条是怎么规定的？',1,0,'AI',1.0000,'YA01-3.4','6',1,NOW() - INTERVAL 13797 MINUTE,1220,NOW() - INTERVAL 13800 MINUTE),
 (18,'处置期间乘客情绪激动怎么安抚？',1,0,'AI',0.4200,'YA01-2.2','2,7,1,12,5',-1,NOW() - INTERVAL 12897 MINUTE,1760,NOW() - INTERVAL 12900 MINUTE),
 (12,'列车清客作业的流程是什么？',0,1,'REFUSE',0.1200,NULL,NULL,NULL,NULL,40,NOW() - INTERVAL 12000 MINUTE),
 (13,'火灾时报告车控室包括哪些内容？',1,0,'AI',0.6600,'YA01-4.1','10,4,9,11,12',1,NOW() - INTERVAL 11397 MINUTE,1890,NOW() - INTERVAL 11400 MINUTE),
 (14,'站台门夹物处置完毕后要做什么？',1,0,'RAW',0.6100,'YA01-3.6','8,3,5,4,6',NULL,NULL,6020,NOW() - INTERVAL 10200 MINUTE),
 (15,'站台门夹人后怎么广播？',1,0,'RAW',0.4500,'YA01-3.5','7,3,2,5,4',1,NOW() - INTERVAL 9897 MINUTE,6100,NOW() - INTERVAL 9900 MINUTE),
 (11,'屏蔽门故障无法关闭怎么办？',0,1,'REFUSE',0.2100,NULL,NULL,-1,NOW() - INTERVAL 8997 MINUTE,52,NOW() - INTERVAL 9000 MINUTE),
 (16,'应急处置的基本原则是什么？',1,0,'AI',0.5300,'YA01-2.1','1,2,3,9,7',1,NOW() - INTERVAL 8397 MINUTE,1690,NOW() - INTERVAL 8400 MINUTE),
 (17,'扑救火灾时如何疏导乘客？',1,0,'AI',0.5700,'YA01-4.3','12,11,7,9,1',NULL,NULL,1840,NOW() - INTERVAL 7680 MINUTE),
 (18,'站台门夹人夹物时首先要做什么？',1,0,'AI',0.8200,'YA01-3.1','3,5,4,6,8',1,NOW() - INTERVAL 7197 MINUTE,1770,NOW() - INTERVAL 7200 MINUTE),
 (13,'屏蔽门故障无法关闭怎么办？',0,1,'REFUSE',0.2100,NULL,NULL,NULL,NULL,47,NOW() - INTERVAL 6000 MINUTE),
 (12,'火势较大无法扑灭时是否需要启动疏散？',1,1,'AI',0.3100,'YA01-4.2','11,12,9,10,1',-1,NOW() - INTERVAL 5757 MINUTE,2210,NOW() - INTERVAL 5760 MINUTE),
 (14,'没有调度同意能取消紧急停车吗？',1,0,'AI',0.6200,'YA01-3.4','6,3,4,8,10',1,NOW() - INTERVAL 4797 MINUTE,1650,NOW() - INTERVAL 4800 MINUTE),
 (11,'发现火情第一步做什么？',1,0,'AI',0.5500,'YA01-4.1','9,10,11,12,3',1,NOW() - INTERVAL 4317 MINUTE,1720,NOW() - INTERVAL 4320 MINUTE),
 (15,'站台门夹人夹物时首先要做什么？',1,0,'RAW',0.8200,'YA01-3.1','3,5,4,6,8',NULL,NULL,6050,NOW() - INTERVAL 3600 MINUTE),
 (16,'被夹乘客受伤了应该怎么办？',1,0,'AI',0.3800,'YA01-3.3','5,3,4,1,7',-1,NOW() - INTERVAL 2997 MINUTE,1980,NOW() - INTERVAL 3000 MINUTE),
 (3,'屏蔽门故障无法关闭怎么办？',0,1,'REFUSE',0.2100,NULL,NULL,NULL,NULL,44,NOW() - INTERVAL 2640 MINUTE),
 (17,'干粉灭火器适用于什么火灾？',1,0,'AI',0.4900,'YA01-4.2','11,9,12,10,1',1,NOW() - INTERVAL 2157 MINUTE,1600,NOW() - INTERVAL 2160 MINUTE),
 (18,'站台门夹物要报告哪些信息？',1,0,'AI',0.6700,'YA01-3.2','4,3,5,10,8',1,NOW() - INTERVAL 1677 MINUTE,1880,NOW() - INTERVAL 1680 MINUTE),
 (12,'乘客在站台晕倒如何处置？',0,1,'REFUSE',0.1700,NULL,NULL,NULL,NULL,39,NOW() - INTERVAL 1200 MINUTE),
 (13,'处置完毕要向谁报告？',1,0,'AI',0.4400,'YA01-3.6','8,4,10,6,3',NULL,NULL,1740,NOW() - INTERVAL 720 MINUTE),
 (14,'对乘客说话有什么要求？',1,0,'AI',0.5200,'YA01-2.2','2,1,7,5,12',1,NOW() - INTERVAL 357 MINUTE,1560,NOW() - INTERVAL 360 MINUTE),
 (11,'站台门夹人时可以先开车再处理吗？',1,0,'AI',0.5900,'YA01-3.1','3,6,4,5,1',NULL,NULL,1810,NOW() - INTERVAL 120 MINUTE);

