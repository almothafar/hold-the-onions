package com.almothafar.yum.api;

import com.almothafar.yum.api.controller.MiscController;
import com.almothafar.yum.api.controller.RecipeController;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class YumControllerApiApplicationTests {

    @Autowired
    private MiscController miscController;

    @Autowired
    private RecipeController recipeController;

    @Test
    void contextLoads() {
        assertThat(miscController).isNotNull();
        assertThat(recipeController).isNotNull();
    }
}
