package com.shengnan.platform.module.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shengnan.platform.module.exam.entity.ExamAnswer;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@Mapper
public interface ExamAnswerMapper extends BaseMapper<ExamAnswer> {

    /** 按试卷统计每道题的答对率 */
    @Select("SELECT a.question_id AS questionId, COUNT(*) AS total, "
            + " SUM(a.right_flag) AS rightCount, ROUND(AVG(a.got_score), 2) AS avgScore "
            + "FROM sp_exam_answer a JOIN sp_exam_record r ON r.id = a.record_id "
            + "WHERE r.paper_id = #{paperId} AND r.status = 1 AND r.is_deleted = 0 "
            + "GROUP BY a.question_id ORDER BY a.sort_no")
    List<Map<String, Object>> statByPaper(@Param("paperId") Long paperId);

    /** 批量统计若干考试记录的答题数与答对数，供列表页展示正确率 */
    @Select("<script>SELECT record_id AS recordId, COUNT(*) AS total, SUM(right_flag) AS rightCount "
            + "FROM sp_exam_answer WHERE record_id IN "
            + "<foreach item='id' collection='recordIds' open='(' separator=',' close=')'>#{id}</foreach> "
            + "GROUP BY record_id</script>")
    List<Map<String, Object>> statByRecords(@Param("recordIds") Collection<Long> recordIds);
}
