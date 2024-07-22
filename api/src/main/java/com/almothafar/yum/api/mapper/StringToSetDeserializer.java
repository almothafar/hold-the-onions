package com.almothafar.yum.api.mapper;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;

import java.io.IOException;
import java.util.Arrays;
import java.util.Set;

import static java.util.Objects.isNull;
import static java.util.stream.Collectors.toSet;

public class StringToSetDeserializer extends JsonDeserializer<Set<String>> {
    @Override
    public Set<String> deserialize(JsonParser parser, DeserializationContext context) throws IOException {
        final String value = parser.getValueAsString();

        if (isNull(value)) {
            return null;
        }

        return Arrays.stream(value.split(",")).collect(toSet());
    }
}
