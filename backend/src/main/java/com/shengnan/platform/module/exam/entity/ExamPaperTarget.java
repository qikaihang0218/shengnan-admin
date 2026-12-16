package com.shengnan.platform.module.exam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 试卷发布范围：target_type = dept / account */
@Data
@TableName("sp_exam_paper_target")
public class ExamPaperTarget {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long paperId;
    private String targetType;
    private Long targetId;
    private String targetName;
    private LocalDateTime createdAt;
}
