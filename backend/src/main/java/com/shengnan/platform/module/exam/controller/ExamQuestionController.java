package com.shengnan.platform.module.exam.controller;

import com.shengnan.platform.common.ApiResult;
import com.shengnan.platform.common.PageResult;
import com.shengnan.platform.module.exam.entity.ExamQuestion;
import com.shengnan.platform.module.exam.service.ExamService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** 题库管理 */
@RestController
@RequestMapping("/api/exam/question")
public class ExamQuestionController {

    private final ExamService service;

    public ExamQuestionController(ExamService service) { this.service = service; }

    @GetMapping("/list")
    @PreAuthorize("hasAuthority('exam:question:list')")
    public ApiResult<PageResult<ExamQuestion>> list(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                    @RequestParam(required = false) Integer type,
                                                    @RequestParam(required = false) Integer difficulty,
                                                    @RequestParam(required = false) String category,
                                                    @RequestParam(required = false) String keyword,
                                                    @RequestParam(required = false) Integer isEnabled) {
        return ApiResult.ok(service.pageQuestions(pageNum, pageSize, type, difficulty, category, keyword, isEnabled));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('exam:question:list')")
    public ApiResult<ExamQuestion> get(@PathVariable Long id) { return ApiResult.ok(service.getQuestion(id)); }

    @PostMapping
    @PreAuthorize("hasAuthority('exam:question:create')")
    public ApiResult<Long> create(@RequestBody ExamQuestion body) { return ApiResult.ok(service.createQuestion(body)); }

    @PutMapping
    @PreAuthorize("hasAuthority('exam:question:update')")
    public ApiResult<Void> update(@RequestBody ExamQuestion body) {
        service.updateQuestion(body);
        return ApiResult.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('exam:question:delete')")
    public ApiResult<Void> remove(@PathVariable Long id) {
        service.removeQuestion(id);
        return ApiResult.ok();
    }
}
