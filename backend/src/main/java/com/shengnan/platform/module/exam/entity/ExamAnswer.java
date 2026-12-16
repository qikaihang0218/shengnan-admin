package com.shengnan.platform.module.exam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 考试答题明细 */
@Data
@TableName("sp_exam_answer")
public class ExamAnswer {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long recordId;
    private Long questionId;
    private Integer sortNo;
    private Integer questionType;
    private Integer questionScore;
    private String userAnswer;
    private String correctAnswer;
    private Integer gotScore;
    private Integer rightFlag;
    private Integer graded;
    private LocalDateTime createdAt;
}
