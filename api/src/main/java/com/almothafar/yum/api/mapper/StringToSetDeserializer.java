package com.almothafar.yum.api.mapper;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

import java.util.Arrays;
import java.util.Set;

import static java.util.Objects.isNull;
import static java.util.stream.Collectors.toSet;

public class StringToSetDeserializer extends ValueDeserializer<Set<String>> {
    @Override
    public Set<String> deserialize(JsonParser parser, DeserializationContext context) {
        final String value = parser.getValueAsString();

        if (isNull(value)) {
            return null;
        }

        return Arrays.stream(value.split(",")).collect(toSet());
    }
}
