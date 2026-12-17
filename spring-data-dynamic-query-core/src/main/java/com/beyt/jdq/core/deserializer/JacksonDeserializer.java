package com.beyt.jdq.core.deserializer;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

public class JacksonDeserializer implements IDeserializer {

    public static final ObjectMapper mapper;

    static {
        // Jackson 3 mappers are immutable: every setting goes through the builder
        mapper = JsonMapper.builder()
                .enable(MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build();
    }

    @Override
    public <T> T deserialize(Object value, Class<T> clazz) throws Exception {
        if (value.getClass().isAssignableFrom(clazz)) {
            return (T) value;
        }

        if (clazz.isEnum()) {
            return (T) Enum.valueOf((Class<Enum>) clazz, value.toString());
        }
        return mapper.readValue(value.toString(), clazz);
    }
}
