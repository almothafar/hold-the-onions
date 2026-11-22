package com.almothafar.yum.api.mapper;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

import static java.util.Objects.isNull;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.toCollection;

public class StringToSetDeserializer extends ValueDeserializer<Set<String>> {
    // "sugar, brown sugar," is [sugar, brown sugar]: items are trimmed, blank ones dropped, and the order kept, so the URL sent to Spoonacular is the same
    // for the same request.
    @Override
    public Set<String> deserialize(JsonParser parser, DeserializationContext context) {
        final String value = parser.getValueAsString();

        if (isNull(value)) {
            return null;
        }

        return Arrays.stream(value.split(",")).map(String::trim).filter(not(String::isEmpty)).collect(toCollection(LinkedHashSet::new));
    }
}
