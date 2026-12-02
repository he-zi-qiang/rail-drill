package com.zwzl.kb.mapper;

import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface KpChunkMapper {
    @Select("SELECT chunk_id FROM kp_chunk WHERE kp_id = #{kpId}")
    List<Long> chunks(@Param("kpId") Long kpId);
}
