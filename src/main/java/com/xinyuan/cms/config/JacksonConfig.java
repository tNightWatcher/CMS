package com.xinyuan.cms.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Jackson 3 配置：统一日期时间序列化格式。
 * <p>接口约定：日期时间输出 {@code yyyy-MM-dd HH:mm:ss}，日期输出 {@code yyyy-MM-dd}。
 * Jackson 3 已移除 JavaTimeModule，java.time 支持内置，此处通过自定义序列化器覆盖默认 ISO 输出。</p>
 */
@Configuration
public class JacksonConfig {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Bean
    public JsonMapperBuilderCustomizer cmsDateTimeCustomizer() {
        return builder -> {
            SimpleModule module = new SimpleModule("cms-datetime-module");
            module.addSerializer(LocalDateTime.class, new ValueSerializer<LocalDateTime>() {
                @Override
                public void serialize(LocalDateTime value, JsonGenerator gen, SerializationContext context) {
                    gen.writeString(value.format(DATE_TIME_FORMATTER));
                }
            });
            module.addSerializer(LocalDate.class, new ValueSerializer<LocalDate>() {
                @Override
                public void serialize(LocalDate value, JsonGenerator gen, SerializationContext context) {
                    gen.writeString(value.format(DATE_FORMATTER));
                }
            });
            builder.addModule(module);
        };
    }
}
