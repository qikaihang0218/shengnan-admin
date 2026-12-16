package com.shengnan.platform.module.exam.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.shengnan.platform.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/** 考试记录：0进行中 1已交卷 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sp_exam_record")
public class ExamRecord extends BaseEntity {
    private Long paperId;
    private String paperTitle;
    private Long accountId;
    private String accountName;
    private String displayName;
    private Long deptId;
    private String deptName;
    private Integer attemptNo;
    private Integer status;
    private LocalDateTime startTime;
    private LocalDateTime expireTime;
    private LocalDateTime submitTime;
    private Integer usedSeconds;
    private String submitType;
    private Integer score;
    private Integer totalScore;
    private Integer passFlag;

    /** 详情接口回填：答对题数 */
    @TableField(exist = false)
    private Integer rightCount;
    /** 详情接口回填：总题数 */
    @TableField(exist = false)
    private Integer totalAnswered;
}
