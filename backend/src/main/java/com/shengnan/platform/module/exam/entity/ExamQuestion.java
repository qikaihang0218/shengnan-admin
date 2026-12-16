package com.shengnan.platform.module.exam.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.shengnan.platform.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 考试题库：0单选 1多选 2判断 3填空 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sp_exam_question")
public class ExamQuestion extends BaseEntity {
    private String content;
    private Integer type;
    private String options;
    private String answer;
    private String analysis;
    private Integer score;
    private Integer difficulty;
    private String category;
    private Boolean isEnabled;
}
