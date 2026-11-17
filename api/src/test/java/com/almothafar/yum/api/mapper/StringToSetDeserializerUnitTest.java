package com.almothafar.yum.api.mapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StringToSetDeserializerUnitTest {

    private final StringToSetDeserializer deserializer = new StringToSetDeserializer();

    @Mock
    private JsonParser parser;

    @Mock
    private DeserializationContext context;

    @BeforeEach
    void setup() {
        when(parser.getValueAsString())
                .thenReturn(null)
                .thenReturn("test1,test2,test3");
    }

    @Test
    void deserializeTest() {
        final Set<String> firstValueIsNull = deserializer.deserialize(parser, context);
        final Set<String> secondValueIsSet = deserializer.deserialize(parser, context);

        assertThat(firstValueIsNull)
                .isNull();

        assertThat(secondValueIsSet)
                .isNotNull()
                .isNotEmpty()
                .hasSize(3)
                .contains("test1", "test2", "test3");
    }
}