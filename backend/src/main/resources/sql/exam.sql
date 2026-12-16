-- ============================================================
-- 胜楠管理平台 - 考试模块增量脚本
-- 适用：已初始化的 shengnan_platform 库（MySQL 5.7+）
-- 特性：可重复执行（幂等）。全新安装请用 init.sql 后再执行本脚本。
-- 变更：题库 / 试卷 / 试卷发布范围 / 考试记录 / 答题明细 5 张表
--       考试管理目录 + exam-* 动作权限 + 考试科目字典
-- ============================================================
USE shengnan_platform;

-- ----------------------------
-- 1. 题库表
-- ----------------------------
CREATE TABLE IF NOT EXISTS sp_exam_question (
  id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  content    TEXT         NOT NULL                COMMENT '题干',
  type       TINYINT(1)   NOT NULL DEFAULT 0      COMMENT '题型 0单选 1多选 2判断 3填空',
  options    VARCHAR(2000) DEFAULT NULL           COMMENT '选项 JSON 数组 [{"key":"A","text":"..."}]',
  answer     VARCHAR(1000) NOT NULL               COMMENT '正确答案：单选A 多选ABD 判断T/F 填空多空用 || 分隔，同义答案用 / 分隔',
  analysis   VARCHAR(1000) DEFAULT NULL           COMMENT '答案解析',
  score      INT          NOT NULL DEFAULT 5      COMMENT '默认分值',
  difficulty TINYINT(1)   NOT NULL DEFAULT 1      COMMENT '难度 0简单 1中等 2困难',
  category   VARCHAR(64)  DEFAULT NULL            COMMENT '科目分类（字典 sys_exam_category）',
  is_enabled TINYINT(1)   NOT NULL DEFAULT 1      COMMENT '是否启用',
  is_deleted TINYINT(1)   DEFAULT 0               COMMENT '是否删除',
  created_by VARCHAR(64)  DEFAULT ''              COMMENT '创建人',
  created_at DATETIME     DEFAULT NULL            COMMENT '创建时间',
  updated_by VARCHAR(64)  DEFAULT ''              COMMENT '更新人',
  updated_at DATETIME     DEFAULT NULL            COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_exam_question_type (type, is_deleted),
  KEY idx_exam_question_category (category)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='考试题库';

-- ----------------------------
-- 2. 试卷表
-- ----------------------------
CREATE TABLE IF NOT EXISTS sp_exam_paper (
  id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  title           VARCHAR(200) NOT NULL                COMMENT '试卷名称',
  description     VARCHAR(1000) DEFAULT NULL           COMMENT '试卷说明',
  category        VARCHAR(64)  DEFAULT NULL            COMMENT '科目分类',
  total_score     INT          NOT NULL DEFAULT 0      COMMENT '总分',
  pass_score      INT          NOT NULL DEFAULT 60     COMMENT '及格分',
  duration        INT          NOT NULL DEFAULT 60     COMMENT '考试时长（分钟）',
  allow_attempts  INT          NOT NULL DEFAULT 1      COMMENT '允许考试次数',
  start_time      DATETIME     DEFAULT NULL            COMMENT '开考时间',
  end_time        DATETIME     DEFAULT NULL            COMMENT '截止时间',
  question_ids    VARCHAR(2000) DEFAULT NULL           COMMENT '题目ID，按顺序逗号分隔',
  question_scores VARCHAR(2000) DEFAULT NULL           COMMENT '每题分值，与题目顺序对应',
  status          TINYINT(1)   NOT NULL DEFAULT 0      COMMENT '状态 0草稿 1已发布 2已结束',
  publish_time    DATETIME     DEFAULT NULL            COMMENT '发布时间',
  is_deleted      TINYINT(1)   DEFAULT 0               COMMENT '是否删除',
  created_by      VARCHAR(64)  DEFAULT ''              COMMENT '创建人',
  created_at      DATETIME     DEFAULT NULL            COMMENT '创建时间',
  updated_by      VARCHAR(64)  DEFAULT ''              COMMENT '更新人',
  updated_at      DATETIME     DEFAULT NULL            COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_exam_paper_status (status, is_deleted)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='考试试卷';

-- ----------------------------
-- 3. 试卷发布范围表（指定可参加的部门 / 人员）
-- ----------------------------
CREATE TABLE IF NOT EXISTS sp_exam_paper_target (
  id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
  paper_id    BIGINT      NOT NULL                COMMENT '试卷ID',
  target_type VARCHAR(16) NOT NULL                COMMENT '范围类型 dept部门 account人员',
  target_id   BIGINT      NOT NULL                COMMENT '部门ID或账号ID',
  target_name VARCHAR(64) DEFAULT NULL            COMMENT '名称快照',
  created_at  DATETIME    DEFAULT NULL            COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_exam_target_paper (paper_id)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='试卷发布范围';

-- ----------------------------
-- 4. 考试记录表
-- ----------------------------
CREATE TABLE IF NOT EXISTS sp_exam_record (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  paper_id      BIGINT       NOT NULL                COMMENT '试卷ID',
  paper_title   VARCHAR(200) DEFAULT NULL            COMMENT '试卷名称快照',
  account_id    BIGINT       NOT NULL                COMMENT '考生账号ID',
  account_name  VARCHAR(64)  DEFAULT NULL            COMMENT '考生账号',
  display_name  VARCHAR(64)  DEFAULT NULL            COMMENT '考生姓名',
  dept_id       BIGINT       DEFAULT NULL            COMMENT '考生部门ID',
  dept_name     VARCHAR(64)  DEFAULT NULL            COMMENT '考生部门名称',
  attempt_no    INT          NOT NULL DEFAULT 1      COMMENT '第几次作答',
  status        TINYINT(1)   NOT NULL DEFAULT 0      COMMENT '状态 0进行中 1已交卷',
  start_time    DATETIME     DEFAULT NULL            COMMENT '开始时间',
  expire_time   DATETIME     DEFAULT NULL            COMMENT '应交卷时间',
  submit_time   DATETIME     DEFAULT NULL            COMMENT '交卷时间',
  used_seconds  INT          DEFAULT 0               COMMENT '用时（秒）',
  submit_type   VARCHAR(16)  DEFAULT NULL            COMMENT '交卷方式 manual手动 timeout超时',
  score         INT          DEFAULT 0               COMMENT '得分',
  total_score   INT          DEFAULT 0               COMMENT '总分',
  pass_flag     TINYINT(1)   DEFAULT 0               COMMENT '是否及格',
  is_deleted    TINYINT(1)   DEFAULT 0               COMMENT '是否删除',
  created_by    VARCHAR(64)  DEFAULT ''              COMMENT '创建人',
  created_at    DATETIME     DEFAULT NULL            COMMENT '创建时间',
  updated_by    VARCHAR(64)  DEFAULT ''              COMMENT '更新人',
  updated_at    DATETIME     DEFAULT NULL            COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_exam_record_paper (paper_id, account_id),
  KEY idx_exam_record_account (account_id, status)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='考试记录';

-- ----------------------------
-- 5. 答题明细表
-- ----------------------------
CREATE TABLE IF NOT EXISTS sp_exam_answer (
  id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  record_id      BIGINT       NOT NULL                COMMENT '考试记录ID',
  question_id    BIGINT       NOT NULL                COMMENT '题目ID',
  sort_no        INT          DEFAULT 0               COMMENT '题号',
  question_type  TINYINT(1)   DEFAULT 0               COMMENT '题型 0单选 1多选 2判断 3填空',
  question_score INT          DEFAULT 0               COMMENT '本题分值',
  user_answer    VARCHAR(1000) DEFAULT NULL           COMMENT '考生答案',
  correct_answer VARCHAR(1000) DEFAULT NULL           COMMENT '正确答案快照',
  got_score      INT          DEFAULT 0               COMMENT '本题得分',
  right_flag     TINYINT(1)   DEFAULT 0               COMMENT '是否答对',
  graded         TINYINT(1)   DEFAULT 0               COMMENT '是否已判分',
  created_at     DATETIME     DEFAULT NULL            COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_exam_answer_record (record_id)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='考试答题明细';

-- ----------------------------
-- 6. 菜单与权限（不存在才插入，保证幂等）
-- ----------------------------
INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 1400, 0, '考试管理', 'catalog', '/exam', 'Layout', 'Notebook', '', 4, 1, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 1400);

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 1401, 1400, '题库管理', 'menu', 'question', 'exam/question/index', 'Collection', 'exam:question:list', 1, 1, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 1401);

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 1402, 1400, '试卷管理', 'menu', 'paper', 'exam/paper/index', 'Document', 'exam:paper:list', 2, 1, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 1402);

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 1403, 1400, '我的考试', 'menu', 'my', 'exam/my/index', 'EditPen', 'exam:take', 3, 1, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 1403);

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 1404, 1400, '成绩记录', 'menu', 'record', 'exam/record/index', 'DataAnalysis', 'exam:record:list', 4, 1, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 1404);

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 140101, 1401, '查询题库', 'action', '', '', '', 'exam:question:list', 1, 0, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 140101);

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 140102, 1401, '新增题目', 'action', '', '', '', 'exam:question:create', 2, 0, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 140102);

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 140103, 1401, '编辑题目', 'action', '', '', '', 'exam:question:update', 3, 0, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 140103);

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 140104, 1401, '删除题目', 'action', '', '', '', 'exam:question:delete', 4, 0, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 140104);

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 140201, 1402, '查询试卷', 'action', '', '', '', 'exam:paper:list', 1, 0, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 140201);

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 140202, 1402, '新增试卷', 'action', '', '', '', 'exam:paper:create', 2, 0, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 140202);

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 140203, 1402, '编辑试卷', 'action', '', '', '', 'exam:paper:update', 3, 0, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 140203);

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 140204, 1402, '删除试卷', 'action', '', '', '', 'exam:paper:delete', 4, 0, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 140204);

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 140205, 1402, '发布撤回', 'action', '', '', '', 'exam:paper:publish', 5, 0, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 140205);

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 140301, 1403, '参加考试', 'action', '', '', '', 'exam:take', 1, 0, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 140301);

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 140401, 1404, '查询成绩', 'action', '', '', '', 'exam:record:list', 1, 0, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 140401);

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 140402, 1404, '成绩统计', 'action', '', '', '', 'exam:record:stat', 2, 0, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 140402);

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 140403, 1404, '删除成绩', 'action', '', '', '', 'exam:record:delete', 3, 0, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 140403);

-- 超级管理员拥有全部考试资源
INSERT INTO sp_role_permission (role_id, permission_id)
SELECT 1, p.id FROM sp_permission p
WHERE p.id BETWEEN 1400 AND 149999
  AND NOT EXISTS (SELECT 1 FROM sp_role_permission rp WHERE rp.role_id = 1 AND rp.permission_id = p.id);

-- 部门管理员：建库建卷 + 组织考试 + 看成绩
INSERT INTO sp_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sp_role r, sp_permission p
WHERE r.role_code = 'dept_admin'
  AND p.id IN (1400, 1401, 1402, 1403, 1404,
               140101, 140102, 140103, 140104,
               140201, 140202, 140203, 140205,
               140301, 140401, 140402)
  AND NOT EXISTS (SELECT 1 FROM sp_role_permission rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

-- 研发人员：只读题库 + 参加考试
INSERT INTO sp_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sp_role r, sp_permission p
WHERE r.role_code = 'developer'
  AND p.id IN (1400, 1401, 1403, 140101, 140301)
  AND NOT EXISTS (SELECT 1 FROM sp_role_permission rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

-- 人事专员：组卷发布 + 参加考试 + 看成绩
INSERT INTO sp_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sp_role r, sp_permission p
WHERE r.role_code = 'hr'
  AND p.id IN (1400, 1402, 1403, 1404, 140101, 140201, 140202, 140203, 140205, 140301, 140401, 140402)
  AND NOT EXISTS (SELECT 1 FROM sp_role_permission rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

-- 审计员：只读
INSERT INTO sp_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sp_role r, sp_permission p
WHERE r.role_code = 'auditor'
  AND p.id IN (1400, 1401, 1402, 1404, 140101, 140201, 140401, 140402)
  AND NOT EXISTS (SELECT 1 FROM sp_role_permission rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

-- ----------------------------
-- 7. 考试科目字典
-- ----------------------------
INSERT INTO sp_dict_type (id, dict_code, dict_name, description, is_enabled, is_deleted, created_at)
SELECT 11, 'sys_exam_category', '考试科目', '题库与试卷的科目分类', 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_dict_type WHERE dict_code = 'sys_exam_category');

INSERT INTO sp_dict_item (type_id, item_label, item_value, sort_no, is_enabled, is_deleted, created_at)
SELECT t.id, d.label, d.val, d.sort, 1, 0, NOW()
FROM sp_dict_type t
JOIN (
  SELECT '安全规范' AS label, 'safety' AS val, 1 AS sort
  UNION ALL SELECT '业务知识', 'business', 2
  UNION ALL SELECT '制度流程', 'process', 3
  UNION ALL SELECT '技术能力', 'tech', 4
  UNION ALL SELECT '综合素质', 'quality', 5
) d
WHERE t.dict_code = 'sys_exam_category'
  AND NOT EXISTS (SELECT 1 FROM sp_dict_item i WHERE i.type_id = t.id AND i.item_value = d.val);

-- ----------------------------
-- 8. 演示题库（按题干去重，可重复执行）
-- ----------------------------
INSERT INTO sp_exam_question (content, type, options, answer, analysis, score, difficulty, category, is_enabled, is_deleted, created_by, created_at)
SELECT d.content, d.type, d.options, d.answer, d.analysis, d.score, d.difficulty, 'safety', 1, 0, 'admin', NOW()
FROM (
  SELECT '发现同事违规操作时，正确的做法是？' AS content, 0 AS type,
         '[{"key":"A","text":"当场制止并上报"},{"key":"B","text":"帮忙隐瞒"},{"key":"C","text":"拍照发朋友圈"},{"key":"D","text":"与自己无关"}]' AS options,
         'A' AS answer, '安全隐患应立即制止并按流程上报。' AS analysis, 5 AS score, 0 AS difficulty
  UNION ALL SELECT '以下哪些属于信息安全的基本要求？', 1,
         '[{"key":"A","text":"账号密码不共享"},{"key":"B","text":"离开座位锁屏"},{"key":"C","text":"密码写在显示器上"},{"key":"D","text":"定期更换密码"}]',
         'ABD', 'C 选项会造成密码泄露风险。', 5, 1
  UNION ALL SELECT '消防器材可以临时挪作他用。', 2, NULL, 'F', '消防器材专物专用，严禁挪用。', 5, 0
  UNION ALL SELECT '公司信息安全实行“____ 负责制”，责任人须对本部门数据安全负责。', 3,
         NULL, '谁主管谁负责/主管', '考查信息安全责任原则。', 10, 2
  UNION ALL SELECT '员工离职时，账号应当如何处理？', 0,
         '[{"key":"A","text":"保留供他人使用"},{"key":"B","text":"及时停用并回收权限"},{"key":"C","text":"改成自己的密码"},{"key":"D","text":"转交给关系好的同事"}]',
         'B', '离职须即时回收账号与权限。', 5, 0
  UNION ALL SELECT '以下哪些行为符合数据保密要求？', 1,
         '[{"key":"A","text":"涉密文件加密存储"},{"key":"B","text":"通过公网网盘传输涉密资料"},{"key":"C","text":"按最小权限访问数据"},{"key":"D","text":"随意丢弃打印件"}]',
         'AC', 'B、D 均存在泄密风险。', 5, 1
  UNION ALL SELECT '安全事故“四不放过”原则包括事故原因未查清不放过。', 2, NULL, 'T',
         '四不放过：原因未查清、责任人未处理、有关人员未受到教育、整改措施未落实均不放过。', 5, 1
  UNION ALL SELECT '公司涉密数据的访问应遵循____ 原则，只授予完成工作所需的最小权限。', 3,
         NULL, '最小权限/最小必要', '考查最小权限原则。', 10, 2
) d
WHERE NOT EXISTS (SELECT 1 FROM sp_exam_question q WHERE q.content = d.content);

-- ----------------------------
-- 9. 演示试卷 + 发布范围 + 成绩（按试卷名称去重）
-- ----------------------------
INSERT INTO sp_exam_paper (title, description, category, total_score, pass_score, duration, allow_attempts,
  start_time, end_time, question_ids, question_scores, status, publish_time, is_deleted, created_by, created_at)
SELECT '2026 年信息安全通识考试', '全员必考，30 分钟，2 次机会。', 'safety',
  (SELECT SUM(q.score) FROM (SELECT score FROM sp_exam_question WHERE category = 'safety' ORDER BY id LIMIT 8) q),
  24, 30, 2,
  DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_ADD(NOW(), INTERVAL 30 DAY),
  (SELECT GROUP_CONCAT(q.id ORDER BY q.id) FROM (SELECT id FROM sp_exam_question WHERE category = 'safety' ORDER BY id LIMIT 8) q),
  (SELECT GROUP_CONCAT(q.score ORDER BY q.id) FROM (SELECT id, score FROM sp_exam_question WHERE category = 'safety' ORDER BY id LIMIT 8) q),
  1, NOW(), 0, 'admin', NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_exam_paper WHERE title = '2026 年信息安全通识考试');

-- 发布范围：默认发布到根部门（覆盖全部下级）
INSERT INTO sp_exam_paper_target (paper_id, target_type, target_id, target_name, created_at)
SELECT p.id, 'dept', d.id, d.dept_name, NOW()
FROM sp_exam_paper p JOIN sp_department d ON d.id = (SELECT MIN(id) FROM sp_department)
WHERE p.title = '2026 年信息安全通识考试'
  AND NOT EXISTS (SELECT 1 FROM sp_exam_paper_target t WHERE t.paper_id = p.id AND t.target_type = 'dept' AND t.target_id = d.id);

SELECT '考试模块初始化完成' AS msg;
