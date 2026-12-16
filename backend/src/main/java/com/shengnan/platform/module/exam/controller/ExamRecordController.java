package com.shengnan.platform.module.exam.controller;

import com.shengnan.platform.common.ApiResult;
import com.shengnan.platform.common.PageResult;
import com.shengnan.platform.module.exam.entity.ExamRecord;
import com.shengnan.platform.module.exam.service.ExamService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 成绩统计：考试记录查询、逐题详情、统计报表 */
@RestController
@RequestMapping("/api/exam/record")
public class ExamRecordController {

    private final ExamService service;

    public ExamRecordController(ExamService service) { this.service = service; }

    @GetMapping("/list")
    @PreAuthorize("hasAuthority('exam:record:list')")
    public ApiResult<PageResult<ExamRecord>> list(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  @RequestParam(required = false) Long paperId,
                                                  @RequestParam(required = false) Integer status,
                                                  @RequestParam(required = false) Integer passFlag,
                                                  @RequestParam(required = false) String keyword) {
        return ApiResult.ok(service.pageRecords(pageNum, pageSize, paperId, status, passFlag, keyword));
    }

    @GetMapping("/stat")
    @PreAuthorize("hasAuthority('exam:record:stat')")
    public ApiResult<Map<String, Object>> stat(@RequestParam(required = false) Long paperId) {
        return ApiResult.ok(service.stat(paperId));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('exam:record:list')")
    public ApiResult<Map<String, Object>> detail(@PathVariable Long id) { return ApiResult.ok(service.recordDetail(id)); }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('exam:record:delete')")
    public ApiResult<Void> remove(@PathVariable Long id) {
        service.removeRecord(id);
        return ApiResult.ok();
    }
}
