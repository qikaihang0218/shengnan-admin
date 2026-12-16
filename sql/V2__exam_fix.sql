-- ============================================================
-- 考试模块数据修复脚本
-- 背景：exam.sql 早期通过 GBK 连接执行，导致写入的中文全部变成字面 '?'，
--       且当时缺少成绩模块的 140401/140402/140403 三个动作权限，
--       1404 的权限标识被写成 exam-record:list（与后端 exam:record:list 不一致）。
-- 作用：按主键回填正确的中文名与权限标识，补齐成绩权限与角色授权。
-- 幂等：全部为 UPDATE / INSERT ... WHERE NOT EXISTS，可重复执行。
-- ============================================================

-- ----------------------------
-- 1. 回填考试菜单与动作权限
-- ----------------------------
UPDATE sp_permission SET resource_name = '考试管理', permission = ''                   WHERE id = 1400;
UPDATE sp_permission SET resource_name = '题库管理', permission = 'exam:question:list'  WHERE id = 1401;
UPDATE sp_permission SET resource_name = '试卷管理', permission = 'exam:paper:list'     WHERE id = 1402;
UPDATE sp_permission SET resource_name = '我的考试', permission = 'exam:take'           WHERE id = 1403;
UPDATE sp_permission SET resource_name = '成绩记录', permission = 'exam:record:list'    WHERE id = 1404;

UPDATE sp_permission SET resource_name = '查询题库', permission = 'exam:question:list'   WHERE id = 140101;
UPDATE sp_permission SET resource_name = '新增题目', permission = 'exam:question:create' WHERE id = 140102;
UPDATE sp_permission SET resource_name = '编辑题目', permission = 'exam:question:update' WHERE id = 140103;
UPDATE sp_permission SET resource_name = '删除题目', permission = 'exam:question:delete' WHERE id = 140104;

UPDATE sp_permission SET resource_name = '查询试卷', permission = 'exam:paper:list'      WHERE id = 140201;
UPDATE sp_permission SET resource_name = '新增试卷', permission = 'exam:paper:create'    WHERE id = 140202;
UPDATE sp_permission SET resource_name = '编辑试卷', permission = 'exam:paper:update'    WHERE id = 140203;
UPDATE sp_permission SET resource_name = '删除试卷', permission = 'exam:paper:delete'    WHERE id = 140204;
UPDATE sp_permission SET resource_name = '发布撤回', permission = 'exam:paper:publish'   WHERE id = 140205;

UPDATE sp_permission SET resource_name = '参加考试', permission = 'exam:take'            WHERE id = 140301;

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 140401, 1404, '查询成绩', 'action', '', '', '', 'exam:record:list', 1, 0, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 140401);

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 140402, 1404, '成绩统计', 'action', '', '', '', 'exam:record:stat', 2, 0, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 140402);

INSERT INTO sp_permission (id, parent_id, resource_name, resource_type, route_path, component, icon_name, permission, sort_no, is_visible, is_enabled, is_deleted, created_at)
SELECT 140403, 1404, '删除成绩', 'action', '', '', '', 'exam:record:delete', 3, 0, 1, 0, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sp_permission WHERE id = 140403);

-- 旧库中这三条已存在但标识写成了 exam-record:*，与后端 exam:record:* 不一致，需回填
UPDATE sp_permission SET resource_name = '查询成绩', permission = 'exam:record:list'   WHERE id = 140401;
UPDATE sp_permission SET resource_name = '成绩统计', permission = 'exam:record:stat'   WHERE id = 140402;
UPDATE sp_permission SET resource_name = '删除成绩', permission = 'exam:record:delete' WHERE id = 140403;

-- 超级管理员补齐全部考试权限
INSERT INTO sp_role_permission (role_id, permission_id)
SELECT 1, p.id FROM sp_permission p
WHERE p.id BETWEEN 1400 AND 149999
  AND NOT EXISTS (SELECT 1 FROM sp_role_permission rp WHERE rp.role_id = 1 AND rp.permission_id = p.id);

-- 部门管理员：可看成绩与统计，不可删成绩
INSERT INTO sp_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sp_role r, sp_permission p
WHERE r.role_code = 'dept_admin' AND p.id IN (1404, 140401, 140402)
  AND NOT EXISTS (SELECT 1 FROM sp_role_permission rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

-- 人事专员：组卷发布 + 参加考试 + 看成绩
INSERT INTO sp_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sp_role r, sp_permission p
WHERE r.role_code = 'hr' AND p.id IN (1400, 1402, 1403, 1404, 140101, 140201, 140202, 140203, 140205, 140301, 140401, 140402)
  AND NOT EXISTS (SELECT 1 FROM sp_role_permission rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

-- 审计员：只读
INSERT INTO sp_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sp_role r, sp_permission p
WHERE r.role_code = 'auditor' AND p.id IN (1400, 1401, 1402, 1404, 140101, 140201, 140401, 140402)
  AND NOT EXISTS (SELECT 1 FROM sp_role_permission rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

-- ----------------------------
-- 2. 回填考试科目字典
-- ----------------------------
UPDATE sp_dict_type SET dict_name = '考试科目', description = '题库与试卷的科目分类' WHERE dict_code = 'sys_exam_category';

UPDATE sp_dict_item i JOIN sp_dict_type t ON t.id = i.type_id AND t.dict_code = 'sys_exam_category'
SET i.item_label = CASE i.item_value
    WHEN 'safety'   THEN '安全规范'
    WHEN 'business' THEN '业务知识'
    WHEN 'process'  THEN '制度流程'
    WHEN 'tech'     THEN '技术能力'
    WHEN 'quality'  THEN '综合素质'
    ELSE i.item_label END
WHERE i.item_label LIKE '%?%';

-- ----------------------------
-- 3. 回填演示题库（按主键 + 题型双重校验，避免误改新建题目）
-- ----------------------------
UPDATE sp_exam_question SET
  content = '发现同事违规操作时，正确的做法是？',
  options = '[{"key":"A","text":"当场制止并上报"},{"key":"B","text":"帮忙隐瞒"},{"key":"C","text":"拍照发朋友圈"},{"key":"D","text":"与自己无关"}]',
  answer = 'A', analysis = '安全隐患应立即制止并按流程上报。'
WHERE id = 1 AND type = 0 AND content LIKE '%?%';

UPDATE sp_exam_question SET
  content = '以下哪些属于信息安全的基本要求？',
  options = '[{"key":"A","text":"账号密码不共享"},{"key":"B","text":"离开座位锁屏"},{"key":"C","text":"密码写在显示器上"},{"key":"D","text":"定期更换密码"}]',
  answer = 'ABD', analysis = 'C 选项会造成密码泄露风险。'
WHERE id = 2 AND type = 1 AND content LIKE '%?%';

UPDATE sp_exam_question SET
  content = '消防器材可以临时挪作他用。', answer = 'F', analysis = '消防器材专物专用，严禁挪用。'
WHERE id = 3 AND type = 2 AND content LIKE '%?%';

UPDATE sp_exam_question SET
  content = '公司信息安全实行“____ 负责制”，责任人须对本部门数据安全负责。',
  answer = '谁主管谁负责/主管', analysis = '考查信息安全责任原则。'
WHERE id = 4 AND type = 3 AND content LIKE '%?%';

UPDATE sp_exam_question SET
  content = '员工离职时，账号应当如何处理？',
  options = '[{"key":"A","text":"保留供他人使用"},{"key":"B","text":"及时停用并回收权限"},{"key":"C","text":"改成自己的密码"},{"key":"D","text":"转交给关系好的同事"}]',
  answer = 'B', analysis = '离职须即时回收账号与权限。'
WHERE id = 5 AND type = 0 AND content LIKE '%?%';

UPDATE sp_exam_question SET
  content = '以下哪些行为符合数据保密要求？',
  options = '[{"key":"A","text":"涉密文件加密存储"},{"key":"B","text":"通过公网网盘传输涉密资料"},{"key":"C","text":"按最小权限访问数据"},{"key":"D","text":"随意丢弃打印件"}]',
  answer = 'AC', analysis = 'B、D 均存在泄密风险。'
WHERE id = 6 AND type = 1 AND content LIKE '%?%';

UPDATE sp_exam_question SET
  content = '安全事故“四不放过”原则包括事故原因未查清不放过。', answer = 'T',
  analysis = '四不放过：原因未查清、责任人未处理、有关人员未受到教育、整改措施未落实均不放过。'
WHERE id = 7 AND type = 2 AND content LIKE '%?%';

UPDATE sp_exam_question SET
  content = '公司涉密数据的访问应遵循____ 原则，只授予完成工作所需的最小权限。',
  answer = '最小权限/最小必要', analysis = '考查最小权限原则。'
WHERE id = 8 AND type = 3 AND content LIKE '%?%';

-- ----------------------------
-- 4. 回填演示试卷名称与说明
-- ----------------------------
UPDATE sp_exam_paper SET title = '2026 年信息安全通识考试', description = '全员必考，30 分钟，2 次机会。'
WHERE id = 1 AND title LIKE '%?%';

-- ----------------------------
-- 5. 清理接口冒烟测试遗留数据
-- ----------------------------
DELETE a FROM sp_exam_answer a JOIN sp_exam_record r ON r.id = a.record_id WHERE r.paper_id = 2;
DELETE FROM sp_exam_record WHERE paper_id = 2;
DELETE FROM sp_exam_paper_target WHERE paper_id = 2;
DELETE FROM sp_exam_paper WHERE id = 2 AND title = 'Smoke test paper';
DELETE FROM sp_exam_question WHERE id = 9 AND content LIKE 'Smoke test%';

SELECT '考试模块数据修复完成' AS msg;
