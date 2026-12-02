package com.zwzl.common.config;

import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** 统一时间格式 yyyy-MM-dd HH:mm:ss（前端日期组件与列表显示均使用该格式） */
@Configuration
public class JacksonConfig {
    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer timeFormat() {
        return b -> b.serializerByType(LocalDateTime.class, new LocalDateTimeSerializer(F))
                .deserializerByType(LocalDateTime.class, new LocalDateTimeDeserializer(F));
    }
}
