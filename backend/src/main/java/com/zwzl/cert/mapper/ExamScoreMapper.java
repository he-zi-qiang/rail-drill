package com.zwzl.cert.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Map;

/** 只读查询 exam / exam_record（M7 刘冠泽负责的表），供资格评定读取理论最好成绩 */
@Mapper
public interface ExamScoreMapper {
    @Select("""
            SELECT er.id AS recordId, er.total_score AS score, er.passed AS passed
            FROM exam_record er JOIN exam e ON er.exam_id = e.id
            WHERE e.plan_id = #{planId} AND er.user_id = #{userId} AND er.published = 1
            ORDER BY er.passed DESC, er.total_score DESC LIMIT 1""")
    Map<String, Object> bestRecord(@Param("planId") Long planId, @Param("userId") Long userId);
}
