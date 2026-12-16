package com.shengnan.platform.module.exam.controller;

import com.shengnan.platform.common.ApiResult;
import com.shengnan.platform.common.PageResult;
import com.shengnan.platform.module.exam.entity.ExamRecord;
import com.shengnan.platform.module.exam.service.ExamService;
import com.shengnan.platform.module.system.entity.DictItem;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 在线考试：我的考试列表、开始作答、暂存、交卷、我的成绩 */
@RestController
@RequestMapping("/api/exam/take")
public class ExamTakeController {

    private final ExamService service;

    public ExamTakeController(ExamService service) { this.service = service; }

    @GetMapping("/list")
    @PreAuthorize("hasAuthority('exam:take')")
    public ApiResult<List<Map<String, Object>>> list() { return ApiResult.ok(service.takeList()); }

    @GetMapping("/categories")
    @PreAuthorize("hasAuthority('exam:take')")
    public ApiResult<List<DictItem>> categories() { return ApiResult.ok(service.categories()); }

    @PostMapping("/{paperId}/start")
    @PreAuthorize("hasAuthority('exam:take')")
    public ApiResult<Map<String, Object>> start(@PathVariable Long paperId) { return ApiResult.ok(service.start(paperId)); }

    @PostMapping("/{recordId}/save")
    @PreAuthorize("hasAuthority('exam:take')")
    public ApiResult<Void> save(@PathVariable Long recordId, @RequestBody Map<String, Object> body) {
        service.saveAnswers(recordId, answers(body));
        return ApiResult.ok();
    }

    @PostMapping("/{recordId}/submit")
    @PreAuthorize("hasAuthority('exam:take')")
    public ApiResult<Map<String, Object>> submit(@PathVariable Long recordId,
                                                 @RequestBody(required = false) Map<String, Object> body) {
        return ApiResult.ok(service.submit(recordId, answers(body)));
    }

    @GetMapping("/records")
    @PreAuthorize("hasAuthority('exam:take')")
    public ApiResult<PageResult<ExamRecord>> myRecords(@RequestParam(defaultValue = "1") int pageNum,
                                                       @RequestParam(defaultValue = "10") int pageSize,
                                                       @RequestParam(required = false) Integer status) {
        return ApiResult.ok(service.myRecords(pageNum, pageSize, status));
    }

    @GetMapping("/records/{recordId}")
    @PreAuthorize("hasAuthority('exam:take')")
    public ApiResult<Map<String, Object>> myRecord(@PathVariable Long recordId) {
        return ApiResult.ok(service.myRecordDetail(recordId));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> answers(Map<String, Object> body) {
        if (body == null) return null;
        Object v = body.get("answers");
        return v instanceof Map ? (Map<String, Object>) v : body;
    }
}
