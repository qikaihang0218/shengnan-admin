package com.shengnan.platform.module.exam.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.shengnan.platform.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 考试试卷：0草稿 1已发布 2已结束 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sp_exam_paper")
public class ExamPaper extends BaseEntity {
    private String title;
    private String description;
    private String category;
    private Integer totalScore;
    private Integer passScore;
    private Integer duration;
    private Integer allowAttempts;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String questionIds;
    private String questionScores;
    private Integer status;
    private LocalDateTime publishTime;

    /** 列表接口回填：题目数量 */
    @TableField(exist = false)
    private Integer questionCount;
}
