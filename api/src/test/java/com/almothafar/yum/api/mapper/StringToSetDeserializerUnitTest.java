package com.almothafar.yum.api.mapper;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StringToSetDeserializerUnitTest {

    private final StringToSetDeserializer deserializer = new StringToSetDeserializer();

    @Mock
    private JsonParser parser;

    @Mock
    private DeserializationContext context;

    private static Stream<Arguments> deserializeProvider() {
        return Stream.of(
                Arguments.of("test1,test2,test3", List.of("test1", "test2", "test3")),
                Arguments.of("sugar, brown sugar ,egg", List.of("sugar", "brown sugar", "egg")),
                Arguments.of("egg,,egg, ,", List.of("egg")),
                Arguments.of(" , ", List.of())
        );
    }

    @Test
    void deserializeNullTest() {
        when(parser.getValueAsString()).thenReturn(null);

        assertThat(deserializer.deserialize(parser, context)).isNull();
    }

    @ParameterizedTest
    @MethodSource("deserializeProvider")
    void deserializeTrimsItemsAndDropsBlankOnes(String value, List<String> expectedItems) {
        when(parser.getValueAsString()).thenReturn(value);

        assertThat(deserializer.deserialize(parser, context)).containsExactlyElementsOf(expectedItems);
    }
}
