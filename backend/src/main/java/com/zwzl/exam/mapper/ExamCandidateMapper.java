package com.zwzl.exam.mapper;

import org.apache.ibatis.annotations.*;

import java.util.List;

/** exam_candidate（复合主键） */
@Mapper
public interface ExamCandidateMapper {
    @Select("SELECT COUNT(*) FROM exam_candidate WHERE exam_id = #{examId} AND user_id = #{userId}")
    int exists(@Param("examId") Long examId, @Param("userId") Long userId);

    @Select("SELECT user_id FROM exam_candidate WHERE exam_id = #{examId}")
    List<Long> users(@Param("examId") Long examId);

    @Select("SELECT exam_id FROM exam_candidate WHERE user_id = #{userId}")
    List<Long> exams(@Param("userId") Long userId);

    @Insert("INSERT IGNORE INTO exam_candidate(exam_id, user_id, source) VALUES(#{examId}, #{userId}, #{source})")
    void insert(@Param("examId") Long examId, @Param("userId") Long userId, @Param("source") String source);
}
