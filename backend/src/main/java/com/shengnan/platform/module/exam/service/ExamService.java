package com.shengnan.platform.module.exam.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shengnan.platform.common.BusinessException;
import com.shengnan.platform.common.PageResult;
import com.shengnan.platform.module.exam.entity.*;
import com.shengnan.platform.module.exam.mapper.*;
import com.shengnan.platform.module.system.entity.Account;
import com.shengnan.platform.module.system.entity.Department;
import com.shengnan.platform.module.system.entity.DictItem;
import com.shengnan.platform.module.system.entity.DictType;
import com.shengnan.platform.module.system.mapper.AccountMapper;
import com.shengnan.platform.module.system.mapper.DepartmentMapper;
import com.shengnan.platform.module.system.mapper.DictItemMapper;
import com.shengnan.platform.module.system.mapper.DictTypeMapper;
import com.shengnan.platform.security.LoginPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 考试模块：题库维护、组卷发布、在线答题、自动判分、成绩统计。
 * 判分规则：单选/判断全对得分；多选须完全一致；填空逐空比对，同义答案用 / 分隔、多空用 || 分隔。
 */
@Service
public class ExamService {

    /** 题型 */
    private static final int SINGLE = 0, MULTI = 1, JUDGE = 2, BLANK = 3;
    /** 试卷状态 */
    private static final int DRAFT = 0, PUBLISHED = 1, FINISHED = 2;
    /** 考试记录状态 */
    private static final int TAKING = 0, SUBMITTED = 1;

    private static final ObjectMapper JSON = new ObjectMapper();

    private final ExamQuestionMapper questionMapper;
    private final ExamPaperMapper paperMapper;
    private final ExamPaperTargetMapper targetMapper;
    private final ExamRecordMapper recordMapper;
    private final ExamAnswerMapper answerMapper;
    private final AccountMapper accountMapper;
    private final DepartmentMapper departmentMapper;
    private final DictTypeMapper dictTypeMapper;
    private final DictItemMapper dictItemMapper;

    public ExamService(ExamQuestionMapper questionMapper, ExamPaperMapper paperMapper,
                       ExamPaperTargetMapper targetMapper, ExamRecordMapper recordMapper,
                       ExamAnswerMapper answerMapper, AccountMapper accountMapper,
                       DepartmentMapper departmentMapper, DictTypeMapper dictTypeMapper,
                       DictItemMapper dictItemMapper) {
        this.questionMapper = questionMapper;
        this.paperMapper = paperMapper;
        this.targetMapper = targetMapper;
        this.recordMapper = recordMapper;
        this.answerMapper = answerMapper;
        this.accountMapper = accountMapper;
        this.departmentMapper = departmentMapper;
        this.dictTypeMapper = dictTypeMapper;
        this.dictItemMapper = dictItemMapper;
    }

    /* ==================== 题库 ==================== */

    public PageResult<ExamQuestion> pageQuestions(int pageNum, int pageSize, Integer type, Integer difficulty,
                                                  String category, String keyword, Integer isEnabled) {
        LambdaQueryWrapper<ExamQuestion> q = Wrappers.<ExamQuestion>lambdaQuery();
        q.eq(type != null, ExamQuestion::getType, type)
         .eq(difficulty != null, ExamQuestion::getDifficulty, difficulty)
         .eq(category != null && !category.isEmpty(), ExamQuestion::getCategory, category);
        if (isEnabled != null) q.eq(ExamQuestion::getIsEnabled, isEnabled == 1);
        if (keyword != null && !keyword.trim().isEmpty()) {
            q.like(ExamQuestion::getContent, keyword.trim());
        }
        q.orderByDesc(ExamQuestion::getId);
        return PageResult.of(questionMapper.selectPage(new Page<>(pageNum, pageSize), q));
    }

    public ExamQuestion getQuestion(Long id) {
        ExamQuestion q = questionMapper.selectById(id);
        if (q == null) throw new BusinessException("题目不存在");
        return q;
    }

    @Transactional
    public Long createQuestion(ExamQuestion body) {
        validateQuestion(body);
        body.setId(null);
        if (body.getIsEnabled() == null) body.setIsEnabled(true);
        questionMapper.insert(body);
        return body.getId();
    }

    @Transactional
    public void updateQuestion(ExamQuestion body) {
        if (body.getId() == null) throw new BusinessException("缺少题目ID");
        if (questionMapper.selectById(body.getId()) == null) throw new BusinessException("题目不存在");
        validateQuestion(body);
        questionMapper.updateById(body);
    }

    private void validateQuestion(ExamQuestion body) {
        if (body.getContent() == null || body.getContent().trim().isEmpty()) {
            throw new BusinessException("题干不能为空");
        }
        Integer type = body.getType();
        if (type == null || type < SINGLE || type > BLANK) throw new BusinessException("请选择题型");
        if (body.getAnswer() == null || body.getAnswer().trim().isEmpty()) throw new BusinessException("请填写正确答案");
        if (type == SINGLE || type == MULTI || type == JUDGE) {
            List<Map<String, Object>> opts = parseOptions(body.getOptions());
            if (type == JUDGE) {
                body.setOptions(null);
            } else {
                if (opts.size() < 2) throw new BusinessException("选择题至少需要 2 个选项");
                Set<String> keys = opts.stream().map(o -> str(o.get("key")).trim().toUpperCase())
                        .collect(Collectors.toCollection(LinkedHashSet::new));
                if (keys.size() != opts.size()) throw new BusinessException("选项编号重复");
                String answer = normalizeChoiceAnswer(body.getAnswer(), type == MULTI);
                for (char c : answer.toCharArray()) {
                    if (!keys.contains(String.valueOf(c))) throw new BusinessException("正确答案包含不存在的选项：" + c);
                }
                body.setAnswer(answer);
            }
            if (type == JUDGE) body.setAnswer(normalizeJudgeAnswer(body.getAnswer()));
        } else {
            body.setOptions(null);
            body.setAnswer(body.getAnswer().trim());
        }
        if (type == JUDGE) body.setAnswer(normalizeJudgeAnswer(body.getAnswer()));
        if (body.getScore() == null || body.getScore() <= 0) body.setScore(5);
        if (body.getDifficulty() == null) body.setDifficulty(1);
    }

    @Transactional
    public void removeQuestion(Long id) {
        if (questionMapper.selectById(id) == null) throw new BusinessException("题目不存在");
        Long used = paperMapper.selectCount(Wrappers.<ExamPaper>lambdaQuery()
                .eq(ExamPaper::getStatus, PUBLISHED)
                .like(ExamPaper::getQuestionIds, String.valueOf(id)));
        if (used != null && used > 0) throw new BusinessException("题目已被已发布试卷引用，请先撤回试卷");
        questionMapper.deleteById(id);
    }

    /** 科目字典（避免考生依赖 dict:list 权限） */
    public List<DictItem> categories() {
        DictType type = dictTypeMapper.selectOne(Wrappers.<DictType>lambdaQuery()
                .eq(DictType::getDictCode, "sys_exam_category").last("LIMIT 1"));
        if (type == null) return Collections.emptyList();
        return dictItemMapper.selectList(Wrappers.<DictItem>lambdaQuery()
                .eq(DictItem::getTypeId, type.getId())
                .eq(DictItem::getIsEnabled, true)
                .orderByAsc(DictItem::getSortNo));
    }

    /* ==================== 试卷 ==================== */

    public PageResult<ExamPaper> pagePapers(int pageNum, int pageSize, Integer status, String category, String keyword) {
        LambdaQueryWrapper<ExamPaper> q = Wrappers.<ExamPaper>lambdaQuery();
        q.eq(status != null, ExamPaper::getStatus, status)
         .eq(category != null && !category.isEmpty(), ExamPaper::getCategory, category);
        if (keyword != null && !keyword.trim().isEmpty()) q.like(ExamPaper::getTitle, keyword.trim());
        q.orderByDesc(ExamPaper::getId);
        IPage<ExamPaper> page = paperMapper.selectPage(new Page<>(pageNum, pageSize), q);
        for (ExamPaper p : page.getRecords()) p.setQuestionCount(questionIds(p).size());
        return PageResult.of(page);
    }

    /** 已发布试卷下拉（成绩页筛选用） */
    public List<Map<String, Object>> paperOptions() {
        return paperMapper.selectList(Wrappers.<ExamPaper>lambdaQuery()
                        .in(ExamPaper::getStatus, PUBLISHED, FINISHED)
                        .orderByDesc(ExamPaper::getId))
                .stream().map(p -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", p.getId());
                    m.put("title", p.getTitle());
                    m.put("status", p.getStatus());
                    return m;
                }).collect(Collectors.toList());
    }

    public Map<String, Object> getPaper(Long id) {
        ExamPaper p = paperMapper.selectById(id);
        if (p == null) throw new BusinessException("试卷不存在");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("paper", p);
        m.put("targets", targetsOf(id));
        m.put("questions", loadQuestions(p));
        return m;
    }

    @Transactional
    public Long createPaper(Map<String, Object> body) {
        ExamPaper paper = bindPaper(body);
        paper.setId(null);
        paper.setStatus(DRAFT);
        paper.setPublishTime(null);
        paperMapper.insert(paper);
        saveTargets(paper.getId(), body.get("targets"));
        return paper.getId();
    }

    @Transactional
    public void updatePaper(Map<String, Object> body) {
        Long id = longOf(body.get("id"));
        if (id == null) throw new BusinessException("缺少试卷ID");
        ExamPaper old = paperMapper.selectById(id);
        if (old == null) throw new BusinessException("试卷不存在");
        if (old.getStatus() != null && old.getStatus() == FINISHED) throw new BusinessException("已结束的试卷不可编辑");
        Long attempts = recordMapper.selectCount(Wrappers.<ExamRecord>lambdaQuery().eq(ExamRecord::getPaperId, id));
        if (attempts != null && attempts > 0) throw new BusinessException("已有考生作答，不可编辑，请复制新试卷");
        ExamPaper paper = bindPaper(body);
        paper.setId(id);
        paper.setStatus(old.getStatus());
        paperMapper.updateById(paper);
        if (body.containsKey("targets")) saveTargets(id, body.get("targets"));
    }

    /** 发布：绑定参考范围后立即生效 */
    @Transactional
    public void publish(Long id, Object targets) {
        ExamPaper p = paperMapper.selectById(id);
        if (p == null) throw new BusinessException("试卷不存在");
        if (p.getStatus() != null && p.getStatus() == FINISHED) throw new BusinessException("已结束的试卷不可发布");
        if (questionIds(p).isEmpty()) throw new BusinessException("试卷未选题，无法发布");
        if (targets != null) saveTargets(id, targets);
        if (countTargets(id) == 0) throw new BusinessException("请先指定参考部门或人员");
        p.setStatus(PUBLISHED);
        p.setPublishTime(LocalDateTime.now());
        paperMapper.updateById(p);
    }

    @Transactional
    public void revoke(Long id) {
        ExamPaper p = paperMapper.selectById(id);
        if (p == null) throw new BusinessException("试卷不存在");
        if (p.getStatus() == null || p.getStatus() != PUBLISHED) throw new BusinessException("仅已发布的试卷可撤回");
        p.setStatus(DRAFT);
        paperMapper.updateById(p);
    }

    @Transactional
    public void finishPaper(Long id) {
        ExamPaper p = paperMapper.selectById(id);
        if (p == null) throw new BusinessException("试卷不存在");
        if (p.getStatus() == null || p.getStatus() != PUBLISHED) throw new BusinessException("仅已发布的试卷可结束");
        p.setStatus(FINISHED);
        paperMapper.updateById(p);
    }

    @Transactional
    public void removePaper(Long id) {
        ExamPaper p = paperMapper.selectById(id);
        if (p == null) throw new BusinessException("试卷不存在");
        if (p.getStatus() != null && p.getStatus() == PUBLISHED) throw new BusinessException("已发布的试卷请先撤回");
        Long attempts = recordMapper.selectCount(Wrappers.<ExamRecord>lambdaQuery().eq(ExamRecord::getPaperId, id));
        if (attempts != null && attempts > 0) throw new BusinessException("该试卷已有考试记录，不可删除");
        paperMapper.deleteById(id);
        targetMapper.delete(Wrappers.<ExamPaperTarget>lambdaQuery().eq(ExamPaperTarget::getPaperId, id));
    }

    private ExamPaper bindPaper(Map<String, Object> body) {
        ExamPaper p = new ExamPaper();
        p.setTitle(str(body.get("title")));
        p.setDescription(str(body.get("description")));
        p.setCategory(str(body.get("category")));
        p.setDuration(intOf(body.get("duration"), 60));
        p.setPassScore(intOf(body.get("passScore"), 60));
        p.setAllowAttempts(Math.max(1, intOf(body.get("allowAttempts"), 1)));
        p.setStartTime(timeOf(body.get("startTime")));
        p.setEndTime(timeOf(body.get("endTime")));

        List<Long> ids = toLongList(body.get("questionIds"));
        if (ids.isEmpty()) throw new BusinessException("请至少选择一道题目");
        List<ExamQuestion> qs = questionMapper.selectBatchIds(ids);
        if (qs.size() != ids.size()) throw new BusinessException("存在无效题目，请重新组卷");
        Map<Long, Integer> scores = scoreMap(body.get("questionScores"));
        List<Long> ordered = new ArrayList<>();
        List<Integer> perScore = new ArrayList<>();
        int total = 0;
        for (ExamQuestion q : qs) {
            if (Boolean.FALSE.equals(q.getIsEnabled())) throw new BusinessException("题目已停用，不可组卷：" + brief(q.getContent()));
            Integer s = scores.getOrDefault(q.getId(), q.getScore() == null ? 5 : q.getScore());
            if (s == null || s <= 0) s = 5;
            ordered.add(q.getId());
            perScore.add(s);
            total += s;
        }
        p.setQuestionIds(join(ordered));
        p.setQuestionScores(join(perScore));
        p.setTotalScore(total);
        if (p.getPassScore() > total) throw new BusinessException("及格分不能大于总分 " + total);
        return p;
    }

    private void saveTargets(Long paperId, Object raw) {
        targetMapper.delete(Wrappers.<ExamPaperTarget>lambdaQuery().eq(ExamPaperTarget::getPaperId, paperId));
        List<Map<String, Object>> list = mapList(raw);
        if (list.isEmpty()) return;
        Set<String> seen = new HashSet<>();
        for (Map<String, Object> t : list) {
            String type = "account".equals(str(t.get("type"))) ? "account" : "dept";
            Long tid = longOf(t.get("id"));
            if (tid == null) continue;
            if (!seen.add(type + ":" + tid)) continue;
            ExamPaperTarget target = new ExamPaperTarget();
            target.setPaperId(paperId);
            target.setTargetType(type);
            target.setTargetId(tid);
            target.setTargetName(nameOf(type, tid));
            target.setCreatedAt(LocalDateTime.now());
            targetMapper.insert(target);
        }
    }

    private long countTargets(Long paperId) {
        Long c = targetMapper.selectCount(Wrappers.<ExamPaperTarget>lambdaQuery()
                .eq(ExamPaperTarget::getPaperId, paperId));
        return c == null ? 0 : c;
    }

    private List<Map<String, Object>> targetsOf(Long paperId) {
        return targetMapper.selectList(Wrappers.<ExamPaperTarget>lambdaQuery()
                .eq(ExamPaperTarget::getPaperId, paperId).orderByAsc(ExamPaperTarget::getId))
                .stream().map(t -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("type", t.getTargetType());
                    m.put("id", t.getTargetId());
                    m.put("name", t.getTargetName());
                    return m;
                }).collect(Collectors.toList());
    }

    private String nameOf(String type, Long id) {
        if ("account".equals(type)) {
            Account a = accountMapper.selectById(id);
            if (a == null) return null;
            return a.getDisplayName() == null || a.getDisplayName().isEmpty() ? a.getUsername() : a.getDisplayName();
        }
        Department d = departmentMapper.selectById(id);
        return d == null ? null : d.getDeptName();
    }

    /* ==================== 我的考试 ==================== */

    /** 当前用户可参加的试卷 + 我的作答情况 */
    public List<Map<String, Object>> takeList() {
        LoginPrincipal me = currentUser();
        List<ExamPaper> papers = paperMapper.selectList(Wrappers.<ExamPaper>lambdaQuery()
                .eq(ExamPaper::getStatus, PUBLISHED).orderByDesc(ExamPaper::getId));
        if (papers.isEmpty()) return Collections.emptyList();
        Set<Long> visible = visiblePaperIds(papers);
        List<ExamRecord> mine = recordMapper.selectList(Wrappers.<ExamRecord>lambdaQuery()
                .eq(ExamRecord::getAccountId, me.getAccountId())
                .in(ExamRecord::getPaperId, papers.stream().map(ExamPaper::getId).collect(Collectors.toList())));
        Map<Long, List<ExamRecord>> byPaper = mine.stream()
                .collect(Collectors.groupingBy(ExamRecord::getPaperId));

        List<Map<String, Object>> out = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (ExamPaper p : papers) {
            if (!visible.contains(p.getId())) continue;
            List<ExamRecord> rs = byPaper.getOrDefault(p.getId(), Collections.emptyList());
            long submitted = rs.stream().filter(r -> SUBMITTED == nz(r.getStatus())).count();
            ExamRecord ongoing = rs.stream().filter(r -> TAKING == nz(r.getStatus())).findFirst().orElse(null);
            ExamRecord best = rs.stream().filter(r -> SUBMITTED == nz(r.getStatus()))
                    .max(Comparator.comparingInt(r -> nz(r.getScore()))).orElse(null);

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getId());
            m.put("title", p.getTitle());
            m.put("description", p.getDescription());
            m.put("category", p.getCategory());
            m.put("totalScore", p.getTotalScore());
            m.put("passScore", p.getPassScore());
            m.put("duration", p.getDuration());
            m.put("allowAttempts", p.getAllowAttempts());
            m.put("startTime", p.getStartTime());
            m.put("endTime", p.getEndTime());
            m.put("questionCount", questionIds(p).size());
            m.put("attempted", (int) submitted);
            m.put("remain", Math.max(0, nz(p.getAllowAttempts()) - (int) submitted));
            m.put("bestScore", best == null ? null : best.getScore());
            m.put("bestPass", best == null ? null : nz(best.getPassFlag()));
            m.put("ongoingRecordId", ongoing == null ? null : ongoing.getId());
            m.put("notStarted", p.getStartTime() != null && p.getStartTime().isAfter(now));
            m.put("expired", p.getEndTime() != null && p.getEndTime().isBefore(now));
            out.add(m);
        }
        return out;
    }

    /** 开始（或继续）一次作答，返回不含答案的试卷 */
    @Transactional
    public Map<String, Object> start(Long paperId) {
        LoginPrincipal me = currentUser();
        ExamPaper p = paperMapper.selectById(paperId);
        if (p == null) throw new BusinessException("试卷不存在");
        if (p.getStatus() == null || p.getStatus() != PUBLISHED) throw new BusinessException("该考试未开放");
        if (!visiblePaperIds(Collections.singletonList(p)).contains(paperId)) {
            throw new BusinessException("你不在本场考试范围内");
        }
        LocalDateTime now = LocalDateTime.now();
        if (p.getStartTime() != null && p.getStartTime().isAfter(now)) throw new BusinessException("考试尚未开始");
        if (p.getEndTime() != null && p.getEndTime().isBefore(now)) throw new BusinessException("考试已结束");

        List<ExamRecord> mine = recordMapper.selectList(Wrappers.<ExamRecord>lambdaQuery()
                .eq(ExamRecord::getPaperId, paperId)
                .eq(ExamRecord::getAccountId, me.getAccountId())
                .orderByAsc(ExamRecord::getId));

        ExamRecord ongoing = mine.stream().filter(r -> TAKING == nz(r.getStatus())).findFirst().orElse(null);
        if (ongoing != null) {
            if (ongoing.getExpireTime() != null && ongoing.getExpireTime().isBefore(now)) {
                grade(ongoing, Collections.emptyMap(), "timeout");
            } else {
                return buildExamView(p, ongoing);
            }
            mine = recordMapper.selectList(Wrappers.<ExamRecord>lambdaQuery()
                    .eq(ExamRecord::getPaperId, paperId)
                    .eq(ExamRecord::getAccountId, me.getAccountId())
                    .orderByAsc(ExamRecord::getId));
        }
        long submitted = mine.stream().filter(r -> SUBMITTED == nz(r.getStatus())).count();
        if (submitted >= nz(p.getAllowAttempts())) {
            throw new BusinessException("考试次数已用完（" + nz(p.getAllowAttempts()) + " 次）");
        }

        ExamRecord record = new ExamRecord();
        record.setPaperId(paperId);
        record.setPaperTitle(p.getTitle());
        record.setAccountId(me.getAccountId());
        record.setAccountName(me.getUsername());
        Account a = accountMapper.selectById(me.getAccountId());
        record.setDisplayName(a == null || a.getDisplayName() == null ? me.getUsername() : a.getDisplayName());
        record.setDeptId(me.getDepartmentId());
        if (me.getDepartmentId() != null) {
            Department d = departmentMapper.selectById(me.getDepartmentId());
            record.setDeptName(d == null ? null : d.getDeptName());
        }
        record.setAttemptNo(mine.size() + 1);
        record.setStatus(TAKING);
        record.setStartTime(now);
        record.setExpireTime(now.plusMinutes(Math.max(1, nz(p.getDuration()))));
        record.setUsedSeconds(0);
        record.setScore(0);
        record.setTotalScore(p.getTotalScore());
        record.setPassFlag(0);
        recordMapper.insert(record);

        List<ExamQuestion> qs = loadQuestions(p);
        List<Integer> scores = scoreList(p);
        for (int i = 0; i < qs.size(); i++) {
            ExamQuestion q = qs.get(i);
            ExamAnswer ans = new ExamAnswer();
            ans.setRecordId(record.getId());
            ans.setQuestionId(q.getId());
            ans.setSortNo(i + 1);
            ans.setQuestionType(q.getType());
            ans.setQuestionScore(i < scores.size() ? scores.get(i) : nz(q.getScore()));
            ans.setUserAnswer("");
            ans.setCorrectAnswer(q.getAnswer());
            ans.setGotScore(0);
            ans.setRightFlag(0);
            ans.setGraded(0);
            ans.setCreatedAt(now);
            answerMapper.insert(ans);
        }
        return buildExamView(p, record);
    }

    /** 进行中的答卷视图（不含答案与解析） */
    private Map<String, Object> buildExamView(ExamPaper p, ExamRecord record) {
        List<ExamQuestion> qs = loadQuestions(p);
        List<ExamAnswer> saved = answerMapper.selectList(Wrappers.<ExamAnswer>lambdaQuery()
                .eq(ExamAnswer::getRecordId, record.getId()).orderByAsc(ExamAnswer::getSortNo));
        Map<Long, String> userAnswers = saved.stream().collect(Collectors.toMap(
                ExamAnswer::getQuestionId, a -> a.getUserAnswer() == null ? "" : a.getUserAnswer(), (x, y) -> x));

        List<Map<String, Object>> questions = new ArrayList<>();
        List<Integer> scores = scoreList(p);
        for (int i = 0; i < qs.size(); i++) {
            ExamQuestion q = qs.get(i);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", q.getId());
            m.put("sortNo", i + 1);
            m.put("content", q.getContent());
            m.put("type", q.getType());
            m.put("options", parseOptions(q.getOptions()));
            m.put("score", i < scores.size() ? scores.get(i) : nz(q.getScore()));
            m.put("userAnswer", userAnswers.getOrDefault(q.getId(), ""));
            questions.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("recordId", record.getId());
        out.put("paperId", p.getId());
        out.put("title", p.getTitle());
        out.put("description", p.getDescription());
        out.put("totalScore", p.getTotalScore());
        out.put("passScore", p.getPassScore());
        out.put("duration", p.getDuration());
        out.put("startTime", record.getStartTime());
        out.put("expireTime", record.getExpireTime());
        long left = record.getExpireTime() == null ? nz(p.getDuration()) * 60L
                : Math.max(0, Duration.between(LocalDateTime.now(), record.getExpireTime()).getSeconds());
        out.put("remainSeconds", left);
        out.put("attemptNo", record.getAttemptNo());
        out.put("status", record.getStatus());
        out.put("questions", questions);
        return out;
    }

    /** 暂存答案 */
    @Transactional
    public void saveAnswers(Long recordId, Map<String, Object> answers) {
        ExamRecord record = ownRecord(recordId);
        if (SUBMITTED == nz(record.getStatus())) throw new BusinessException("已交卷，不可修改");
        applyUserAnswers(recordId, answers);
    }

    /** 交卷并自动判分 */
    @Transactional
    public Map<String, Object> submit(Long recordId, Map<String, Object> answers) {
        ExamRecord record = ownRecord(recordId);
        if (SUBMITTED == nz(record.getStatus())) throw new BusinessException("请勿重复交卷");
        applyUserAnswers(recordId, answers);
        String type = record.getExpireTime() != null && record.getExpireTime().isBefore(LocalDateTime.now())
                ? "timeout" : "manual";
        grade(record, answers, type);
        return myRecordDetail(recordId);
    }

    private void applyUserAnswers(Long recordId, Map<String, Object> answers) {
        if (answers == null || answers.isEmpty()) return;
        List<ExamAnswer> list = answerMapper.selectList(Wrappers.<ExamAnswer>lambdaQuery()
                .eq(ExamAnswer::getRecordId, recordId));
        for (ExamAnswer a : list) {
            Object v = answers.get(String.valueOf(a.getQuestionId()));
            if (v == null) continue;
            String text = String.valueOf(v).trim();
            if (nz(a.getQuestionType()) == MULTI) text = normalizeChoiceAnswer(text, true);
            else if (nz(a.getQuestionType()) == SINGLE) text = text.toUpperCase();
            a.setUserAnswer(text);
            answerMapper.updateById(a);
        }
    }

    private ExamRecord ownRecord(Long recordId) {
        ExamRecord record = recordMapper.selectById(recordId);
        if (record == null) throw new BusinessException("考试记录不存在");
        LoginPrincipal me = currentUser();
        if (!record.getAccountId().equals(me.getAccountId()) && !me.isSuperAdmin()) {
            throw new BusinessException("只能操作本人的考试");
        }
        return record;
    }

    /** 判分：按题目类型比对，写入每题得分与总分 */
    private void grade(ExamRecord record, Map<String, Object> ignored, String submitType) {
        List<ExamAnswer> list = answerMapper.selectList(Wrappers.<ExamAnswer>lambdaQuery()
                .eq(ExamAnswer::getRecordId, record.getId()).orderByAsc(ExamAnswer::getSortNo));
        int total = 0, got = 0, right = 0;
        for (ExamAnswer a : list) {
            ExamQuestion q = questionMapper.selectById(a.getQuestionId());
            String correct = q == null ? a.getCorrectAnswer() : q.getAnswer();
            boolean ok = isRight(a.getQuestionType(), a.getUserAnswer(), correct);
            int score = ok ? nz(a.getQuestionScore()) : 0;
            a.setCorrectAnswer(correct);
            a.setGotScore(score);
            a.setRightFlag(ok ? 1 : 0);
            a.setGraded(1);
            answerMapper.updateById(a);
            total += nz(a.getQuestionScore());
            got += score;
            if (ok) right++;
        }
        ExamPaper p = paperMapper.selectById(record.getPaperId());
        int passScore = p == null || p.getPassScore() == null ? 60 : p.getPassScore();
        record.setStatus(SUBMITTED);
        record.setSubmitTime(LocalDateTime.now());
        record.setSubmitType(submitType);
        record.setUsedSeconds((int) Math.max(0,
                Duration.between(record.getStartTime(), record.getSubmitTime()).getSeconds()));
        record.setScore(got);
        record.setTotalScore(total > 0 ? total : nz(record.getTotalScore()));
        record.setPassFlag(got >= passScore ? 1 : 0);
        recordMapper.updateById(record);
        record.setTotalAnswered(list.size());
        record.setRightCount(right);
    }

    private boolean isRight(Integer type, String user, String correct) {
        String u = user == null ? "" : user.trim();
        String c = correct == null ? "" : correct.trim();
        if (u.isEmpty() || c.isEmpty()) return false;
        int t = type == null ? SINGLE : type;
        if (t == JUDGE) {
            try {
                return normalizeJudgeAnswer(u).equals(normalizeJudgeAnswer(c));
            } catch (BusinessException e) {
                return false;
            }
        }
        if (t == MULTI) return normalizeChoiceAnswer(u, true).equals(normalizeChoiceAnswer(c, true));
        if (t == BLANK) return isBlanksRight(u, c);
        return normalizeChoiceAnswer(u, false).equals(normalizeChoiceAnswer(c, false));
    }

    /** 填空：多空用 || 分隔逐空比对，同义答案用 / 分隔，全部空正确才算对 */
    private boolean isBlanksRight(String user, String correct) {
        String[] cs = correct.split("\\|\\|");
        String[] us = user.split("\\|\\|");
        if (us.length < cs.length) return false;
        for (int i = 0; i < cs.length; i++) {
            String expect = cs[i].trim();
            String actual = us[i].trim();
            if (actual.isEmpty()) return false;
            boolean hit = false;
            for (String syn : expect.split("/")) {
                String s = syn.trim();
                if (!s.isEmpty() && normText(actual).equalsIgnoreCase(normText(s))) {
                    hit = true;
                    break;
                }
            }
            if (!hit) return false;
        }
        return true;
    }

    private static String normText(String s) {
        return s.replaceAll("\\s+", "");
    }

    /* ==================== 成绩 ==================== */

    /** 我的考试记录 */
    public PageResult<ExamRecord> myRecords(int pageNum, int pageSize, Integer status) {
        LambdaQueryWrapper<ExamRecord> q = Wrappers.<ExamRecord>lambdaQuery()
                .eq(ExamRecord::getAccountId, currentUser().getAccountId())
                .eq(status != null, ExamRecord::getStatus, status)
                .orderByDesc(ExamRecord::getId);
        return PageResult.of(recordMapper.selectPage(new Page<>(pageNum, pageSize), q));
    }

    /** 成绩详情（含逐题解析） */
    public Map<String, Object> myRecordDetail(Long recordId) {
        ExamRecord record = ownRecord(recordId);
        return detail(record, true);
    }

    /** 管理端成绩列表：按角色数据范围过滤 */
    public PageResult<ExamRecord> pageRecords(int pageNum, int pageSize, Long paperId, Integer status,
                                             Integer passFlag, String keyword) {
        LambdaQueryWrapper<ExamRecord> q = Wrappers.<ExamRecord>lambdaQuery();
        q.eq(paperId != null, ExamRecord::getPaperId, paperId)
         .eq(status != null, ExamRecord::getStatus, status)
         .eq(passFlag != null, ExamRecord::getPassFlag, passFlag);
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = keyword.trim();
            q.and(w -> w.like(ExamRecord::getAccountName, k)
                    .or().like(ExamRecord::getDisplayName, k)
                    .or().like(ExamRecord::getPaperTitle, k));
        }
        applyScope(q);
        q.orderByDesc(ExamRecord::getScore).orderByDesc(ExamRecord::getId);
        PageResult<ExamRecord> page = PageResult.of(recordMapper.selectPage(new Page<>(pageNum, pageSize), q));
        fillAnswerCounts(page.getRecords());
        return page;
    }

    /** 列表页正确率所需的答对数/总题数，按记录批量回填 */
    private void fillAnswerCounts(List<ExamRecord> records) {
        if (records == null || records.isEmpty()) return;
        List<Long> ids = records.stream().map(ExamRecord::getId).collect(Collectors.toList());
        Map<Long, Map<String, Object>> byRecord = new HashMap<>();
        for (Map<String, Object> row : answerMapper.statByRecords(ids)) {
            Object rid = row.get("recordId");
            if (rid != null) byRecord.put(Long.valueOf(String.valueOf(rid)), row);
        }
        for (ExamRecord r : records) {
            Map<String, Object> row = byRecord.get(r.getId());
            r.setTotalAnswered(row == null ? 0 : Integer.parseInt(String.valueOf(row.get("total"))));
            Object right = row == null ? null : row.get("rightCount");
            r.setRightCount(right == null ? 0 : Integer.parseInt(String.valueOf(right)));
        }
    }

    private void applyScope(LambdaQueryWrapper<ExamRecord> q) {
        LoginPrincipal me = currentUser();
        if (me.isSuperAdmin()) return;
        String scope = me.getDataScope() == null ? "self" : me.getDataScope();
        if ("dept".equals(scope) && me.getDepartmentId() != null) {
            q.eq(ExamRecord::getDeptId, me.getDepartmentId());
        } else if ("dept_tree".equals(scope) && me.getDepartmentId() != null) {
            q.in(ExamRecord::getDeptId, departmentTree(me.getDepartmentId()));
        } else if (!"all".equals(scope)) {
            q.eq(ExamRecord::getAccountId, me.getAccountId());
        }
    }

    public Map<String, Object> recordDetail(Long recordId) {
        ExamRecord record = recordMapper.selectById(recordId);
        if (record == null) throw new BusinessException("考试记录不存在");
        LoginPrincipal me = currentUser();
        if (!record.getAccountId().equals(me.getAccountId()) && !me.isSuperAdmin()) {
            String scope = me.getDataScope() == null ? "self" : me.getDataScope();
            if ("self".equals(scope)) throw new BusinessException("无权查看他人成绩");
            if ("dept".equals(scope) && !Objects.equals(record.getDeptId(), me.getDepartmentId())) {
                throw new BusinessException("无权查看该部门成绩");
            }
            if ("dept_tree".equals(scope) && me.getDepartmentId() != null
                    && !departmentTree(me.getDepartmentId()).contains(record.getDeptId())) {
                throw new BusinessException("无权查看该部门成绩");
            }
        }
        return detail(record, true);
    }

    private Map<String, Object> detail(ExamRecord record, boolean withAnalysis) {
        List<ExamAnswer> answers = answerMapper.selectList(Wrappers.<ExamAnswer>lambdaQuery()
                .eq(ExamAnswer::getRecordId, record.getId()).orderByAsc(ExamAnswer::getSortNo));
        List<Map<String, Object>> items = new ArrayList<>();
        int right = 0;
        for (ExamAnswer a : answers) {
            ExamQuestion q = questionMapper.selectById(a.getQuestionId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("sortNo", a.getSortNo());
            m.put("questionId", a.getQuestionId());
            m.put("type", a.getQuestionType());
            m.put("content", q == null ? "(题目已删除)" : q.getContent());
            m.put("options", q == null ? Collections.emptyList() : parseOptions(q.getOptions()));
            m.put("score", a.getQuestionScore());
            m.put("userAnswer", a.getUserAnswer());
            m.put("gotScore", a.getGotScore());
            m.put("rightFlag", a.getRightFlag());
            if (withAnalysis) {
                m.put("correctAnswer", a.getCorrectAnswer());
                m.put("analysis", q == null ? null : q.getAnalysis());
            }
            if (nz(a.getRightFlag()) == 1) right++;
            items.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("record", record);
        out.put("rightCount", right);
        out.put("wrongCount", items.size() - right);
        out.put("answers", items);
        return out;
    }

    /** 试卷成绩统计 + 每题答对率 */
    public Map<String, Object> stat(Long paperId) {
        LambdaQueryWrapper<ExamRecord> q = Wrappers.<ExamRecord>lambdaQuery()
                .eq(ExamRecord::getStatus, SUBMITTED);
        if (paperId != null) q.eq(ExamRecord::getPaperId, paperId);
        applyScope(q);
        List<ExamRecord> list = recordMapper.selectList(q);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("attempts", list.size());
        m.put("people", list.stream().map(ExamRecord::getAccountId).distinct().count());
        int[] scores = list.stream().mapToInt(r -> nz(r.getScore())).toArray();
        m.put("avgScore", scores.length == 0 ? 0 : Math.round(Arrays.stream(scores).average().orElse(0) * 100) / 100.0);
        m.put("maxScore", scores.length == 0 ? 0 : Arrays.stream(scores).max().orElse(0));
        m.put("minScore", scores.length == 0 ? 0 : Arrays.stream(scores).min().orElse(0));
        long pass = list.stream().filter(r -> nz(r.getPassFlag()) == 1).count();
        m.put("passCount", pass);
        m.put("passRate", list.isEmpty() ? 0 : Math.round(pass * 10000.0 / list.size()) / 100.0);

        List<Map<String, Object>> buckets = new ArrayList<>();
        int[][] ranges = {{0, 59}, {60, 69}, {70, 79}, {80, 89}, {90, 100}};
        String[] labels = {"60 以下", "60-69", "70-79", "80-89", "90 以上"};
        for (int i = 0; i < ranges.length; i++) {
            int lo = ranges[i][0], hi = ranges[i][1];
            long c = list.stream().filter(r -> {
                int total = Math.max(1, nz(r.getTotalScore()));
                int pct = nz(r.getScore()) * 100 / total;
                return pct >= lo && pct <= hi;
            }).count();
            Map<String, Object> b = new LinkedHashMap<>();
            b.put("label", labels[i]);
            b.put("count", c);
            buckets.add(b);
        }
        m.put("segments", buckets);
        m.put("questions", paperId == null ? Collections.emptyList() : answerMapper.statByPaper(paperId));
        return m;
    }

    @Transactional
    public void removeRecord(Long id) {
        ExamRecord r = recordMapper.selectById(id);
        if (r == null) throw new BusinessException("考试记录不存在");
        recordMapper.deleteById(id);
        answerMapper.delete(Wrappers.<ExamAnswer>lambdaQuery().eq(ExamAnswer::getRecordId, id));
    }

    /* ==================== 参考范围 ==================== */

    /** 在给定试卷中筛出当前用户可见的（目标部门含下级部门） */
    private Set<Long> visiblePaperIds(List<ExamPaper> papers) {
        LoginPrincipal me = currentUser();
        if (me.isSuperAdmin()) {
            return papers.stream().map(ExamPaper::getId).collect(Collectors.toSet());
        }
        List<Long> ids = papers.stream().map(ExamPaper::getId).collect(Collectors.toList());
        if (ids.isEmpty()) return Collections.emptySet();
        List<ExamPaperTarget> targets = targetMapper.selectList(Wrappers.<ExamPaperTarget>lambdaQuery()
                .in(ExamPaperTarget::getPaperId, ids));
        if (targets.isEmpty()) return Collections.emptySet();
        Map<Long, List<ExamPaperTarget>> byPaper = targets.stream()
                .collect(Collectors.groupingBy(ExamPaperTarget::getPaperId));

        // 目标部门子树缓存，避免同部门重复展开
        Map<Long, List<Long>> treeCache = new HashMap<>();
        Set<Long> out = new HashSet<>();
        for (Long pid : ids) {
            for (ExamPaperTarget t : byPaper.getOrDefault(pid, Collections.emptyList())) {
                if ("account".equals(t.getTargetType())) {
                    if (me.getAccountId().equals(t.getTargetId())) {
                        out.add(pid);
                        break;
                    }
                } else if (me.getDepartmentId() != null) {
                    List<Long> tree = treeCache.computeIfAbsent(t.getTargetId(), this::departmentTree);
                    if (tree.contains(me.getDepartmentId())) {
                        out.add(pid);
                        break;
                    }
                }
            }
        }
        return out;
    }

    private List<Long> departmentTree(Long rootId) {
        List<Department> all = departmentMapper.selectList(null);
        Map<Long, List<Long>> byParent = new HashMap<>();
        for (Department d : all) {
            byParent.computeIfAbsent(d.getParentId() == null ? 0L : d.getParentId(),
                    k -> new ArrayList<>()).add(d.getId());
        }
        List<Long> out = new ArrayList<>();
        Deque<Long> stack = new ArrayDeque<>();
        stack.push(rootId);
        while (!stack.isEmpty()) {
            Long cur = stack.pop();
            if (out.contains(cur)) continue;
            out.add(cur);
            for (Long child : byParent.getOrDefault(cur, Collections.emptyList())) stack.push(child);
        }
        return out;
    }

    /* ==================== 通用 ==================== */

    private List<ExamQuestion> loadQuestions(ExamPaper p) {
        List<Long> ids = questionIds(p);
        if (ids.isEmpty()) return Collections.emptyList();
        Map<Long, ExamQuestion> byId = questionMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(ExamQuestion::getId, q -> q, (x, y) -> x));
        List<ExamQuestion> out = new ArrayList<>();
        for (Long id : ids) if (byId.containsKey(id)) out.add(byId.get(id));
        return out;
    }

    private List<Long> questionIds(ExamPaper p) {
        return splitToLong(p.getQuestionIds());
    }

    private List<Integer> scoreList(ExamPaper p) {
        List<Integer> out = new ArrayList<>();
        if (p.getQuestionScores() == null || p.getQuestionScores().trim().isEmpty()) return out;
        for (String s : p.getQuestionScores().split(",")) {
            try { out.add(Integer.parseInt(s.trim())); } catch (NumberFormatException ignored) { }
        }
        return out;
    }

    private static List<Map<String, Object>> parseOptions(String json) {
        if (json == null || json.trim().isEmpty()) return Collections.emptyList();
        try {
            return JSON.readValue(json, new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    /** 选项答案规范化：去分隔符、转大写、排序去重 */
    private static String normalizeChoiceAnswer(String raw, boolean multi) {
        String s = raw == null ? "" : raw.toUpperCase().replaceAll("[^A-Z]", "");
        if (s.isEmpty()) throw new BusinessException("答案格式不正确");
        if (!multi) return s.substring(0, 1);
        char[] chars = s.toCharArray();
        Arrays.sort(chars);
        StringBuilder sb = new StringBuilder();
        char prev = 0;
        for (char c : chars) {
            if (c != prev) sb.append(c);
            prev = c;
        }
        return sb.toString();
    }

    /** 判断答案统一为 T / F */
    private static String normalizeJudgeAnswer(String raw) {
        String s = raw == null ? "" : raw.trim().toUpperCase();
        switch (s) {
            case "T": case "TRUE": case "1": case "A": case "正确": case "对": case "是":
                return "T";
            case "F": case "FALSE": case "0": case "B": case "错误": case "错": case "否":
                return "F";
            default:
                throw new BusinessException("判断题答案只能是正确或错误");
        }
    }

    private static List<Long> splitToLong(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new ArrayList<>();
        List<Long> out = new ArrayList<>();
        for (String s : raw.split(",")) {
            String t = s.trim();
            if (t.matches("\\d{1,18}")) out.add(Long.valueOf(t));
        }
        return out;
    }

    private static List<Long> toLongList(Object raw) {
        List<Long> out = new ArrayList<>();
        if (raw == null) return out;
        if (raw instanceof Collection) {
            for (Object o : (Collection<?>) raw) {
                Long v = longOf(o);
                if (v != null && !out.contains(v)) out.add(v);
            }
            return out;
        }
        for (String s : String.valueOf(raw).split(",")) {
            String t = s.trim();
            if (t.matches("\\d{1,18}") && !out.contains(Long.valueOf(t))) out.add(Long.valueOf(t));
        }
        return out;
    }

    private static Map<Long, Integer> scoreMap(Object raw) {
        Map<Long, Integer> out = new LinkedHashMap<>();
        if (raw instanceof Map) {
            ((Map<?, ?>) raw).forEach((k, v) -> {
                Long id = longOf(k);
                Integer s = intOf(v, 0);
                if (id != null && s != null && s > 0) out.put(id, s);
            });
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> mapList(Object raw) {
        if (raw == null) return Collections.emptyList();
        if (raw instanceof Collection) {
            List<Map<String, Object>> out = new ArrayList<>();
            for (Object o : (Collection<?>) raw) if (o instanceof Map) out.add((Map<String, Object>) o);
            return out;
        }
        try {
            return JSON.readValue(String.valueOf(raw), new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private static String join(List<?> list) {
        return list.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    private static String str(Object o) { return o == null ? null : String.valueOf(o).trim(); }

    private static Long longOf(Object o) {
        if (o == null) return null;
        if (o instanceof Number) return ((Number) o).longValue();
        String s = String.valueOf(o).trim();
        return s.matches("\\d{1,18}") ? Long.valueOf(s) : null;
    }

    private static Integer intOf(Object o, int def) {
        Long v = longOf(o);
        return v == null ? def : v.intValue();
    }

    private static LocalDateTime timeOf(Object o) {
        String s = str(o);
        if (s == null || s.isEmpty()) return null;
        s = s.replace('T', ' ');
        if (s.length() == 16) s = s + ":00";
        try {
            return LocalDateTime.parse(s.replace(' ', 'T'));
        } catch (Exception e) {
            return null;
        }
    }

    private static int nz(Integer v) { return v == null ? 0 : v; }

    private static String brief(String s) {
        if (s == null) return "";
        return s.length() > 20 ? s.substring(0, 20) + "..." : s;
    }

    private LoginPrincipal currentUser() {
        Object p = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if (p instanceof LoginPrincipal) return (LoginPrincipal) p;
        throw new BusinessException("未登录");
    }
}
