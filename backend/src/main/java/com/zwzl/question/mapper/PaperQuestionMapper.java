package com.zwzl.question.mapper;

import org.apache.ibatis.annotations.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** paper_question（复合主键），用 SQL 直接读写 */
@Mapper
public interface PaperQuestionMapper {
    @Select("SELECT question_id AS questionId, score, sort_no AS sortNo FROM paper_question WHERE paper_id = #{paperId} ORDER BY sort_no")
    List<Map<String, Object>> list(@Param("paperId") Long paperId);

    @Insert("INSERT INTO paper_question(paper_id, question_id, score, sort_no) VALUES(#{paperId}, #{questionId}, #{score}, #{sortNo})")
    void insert(@Param("paperId") Long paperId, @Param("questionId") Long questionId, @Param("score") BigDecimal score, @Param("sortNo") int sortNo);
}
