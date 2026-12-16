package com.shengnan.platform.module.exam.controller;

import com.shengnan.platform.common.ApiResult;
import com.shengnan.platform.common.PageResult;
import com.shengnan.platform.module.exam.entity.ExamPaper;
import com.shengnan.platform.module.exam.service.ExamService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 试卷管理：组卷、发布范围、发布/撤回/结束 */
@RestController
@RequestMapping("/api/exam/paper")
public class ExamPaperController {

    private final ExamService service;

    public ExamPaperController(ExamService service) { this.service = service; }

    @GetMapping("/list")
    @PreAuthorize("hasAuthority('exam:paper:list')")
    public ApiResult<PageResult<ExamPaper>> list(@RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize,
                                                 @RequestParam(required = false) Integer status,
                                                 @RequestParam(required = false) String category,
                                                 @RequestParam(required = false) String keyword) {
        return ApiResult.ok(service.pagePapers(pageNum, pageSize, status, category, keyword));
    }

    @GetMapping("/options")
    @PreAuthorize("hasAuthority('exam:paper:list')")
    public ApiResult<List<Map<String, Object>>> options() { return ApiResult.ok(service.paperOptions()); }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('exam:paper:list')")
    public ApiResult<Map<String, Object>> get(@PathVariable Long id) { return ApiResult.ok(service.getPaper(id)); }

    @PostMapping
    @PreAuthorize("hasAuthority('exam:paper:create')")
    public ApiResult<Long> create(@RequestBody Map<String, Object> body) { return ApiResult.ok(service.createPaper(body)); }

    @PutMapping
    @PreAuthorize("hasAuthority('exam:paper:update')")
    public ApiResult<Void> update(@RequestBody Map<String, Object> body) {
        service.updatePaper(body);
        return ApiResult.ok();
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize("hasAuthority('exam:paper:publish')")
    public ApiResult<Void> publish(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        service.publish(id, body == null ? null : body.get("targets"));
        return ApiResult.ok();
    }

    @PostMapping("/{id}/revoke")
    @PreAuthorize("hasAuthority('exam:paper:publish')")
    public ApiResult<Void> revoke(@PathVariable Long id) {
        service.revoke(id);
        return ApiResult.ok();
    }

    @PostMapping("/{id}/finish")
    @PreAuthorize("hasAuthority('exam:paper:publish')")
    public ApiResult<Void> finish(@PathVariable Long id) {
        service.finishPaper(id);
        return ApiResult.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('exam:paper:delete')")
    public ApiResult<Void> remove(@PathVariable Long id) {
        service.removePaper(id);
        return ApiResult.ok();
    }
}
