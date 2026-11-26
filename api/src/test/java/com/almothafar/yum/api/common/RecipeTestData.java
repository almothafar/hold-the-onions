package com.almothafar.yum.api.common;

import com.almothafar.yum.api.dto.IngredientDTO;
import com.almothafar.yum.api.dto.NutritionDTO;
import com.almothafar.yum.api.dto.NutritionUnitDTO;
import com.almothafar.yum.api.dto.RecipeDetailsDTO;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Stream;

public class RecipeTestData {
    public static RecipeDetailsDTO getSingleSample(int id, String title) {

        final NutritionUnitDTO calories = new NutritionUnitDTO().setName("Calories").setAmount(BigDecimal.valueOf(144.75)).setUnit("kcal").setPercentOfDailyNeeds(BigDecimal.valueOf(7.24F));
        final NutritionUnitDTO sugar = new NutritionUnitDTO().setName("Sugar").setAmount(BigDecimal.valueOf(22.91)).setUnit("g").setPercentOfDailyNeeds(BigDecimal.valueOf(25.46F));
        final NutritionUnitDTO fat = new NutritionUnitDTO().setName("Fat").setAmount(BigDecimal.valueOf(0.23)).setUnit("g").setPercentOfDailyNeeds(BigDecimal.valueOf(0.35F));

        final NutritionUnitDTO flourCalories = new NutritionUnitDTO().setName("Calories").setAmount(BigDecimal.valueOf(5.1)).setUnit("kcal");
        final NutritionUnitDTO flourFat = new NutritionUnitDTO().setName("Fat").setAmount(BigDecimal.valueOf(0.04)).setUnit("g");
        final IngredientDTO flour = (IngredientDTO) new IngredientDTO().setId(20080).setNutrients(List.of(flourCalories, flourFat)).setName("flour").setAmount(BigDecimal.valueOf(0.1)).setUnit("cups");

        final NutritionUnitDTO saltCalories = new NutritionUnitDTO().setName("Calories").setAmount(BigDecimal.ZERO).setUnit("kcal");
        final NutritionUnitDTO saltFat = new NutritionUnitDTO().setName("Fat").setAmount(BigDecimal.ZERO).setUnit("g");
        final IngredientDTO salt = (IngredientDTO) new IngredientDTO().setId(20080).setNutrients(List.of(saltCalories, saltFat)).setName("salt").setAmount(BigDecimal.valueOf(0.5)).setUnit("tsp");

        final NutritionUnitDTO cinnamonCalories = new NutritionUnitDTO().setName("Calories").setAmount(BigDecimal.valueOf(0.32)).setUnit("kcal");
        final NutritionUnitDTO cinnamonFat = new NutritionUnitDTO().setName("Fat").setAmount(BigDecimal.ZERO).setUnit("g");
        final IngredientDTO cinnamon = (IngredientDTO) new IngredientDTO().setId(20080).setNutrients(List.of(cinnamonCalories, cinnamonFat)).setName("cinnamon").setAmount(BigDecimal.valueOf(0.5)).setUnit("tsp");

        final NutritionDTO nutritionDTO = new NutritionDTO().setNutrients(List.of(calories, sugar, fat)).setIngredients(List.of(flour, salt, cinnamon));

        return (RecipeDetailsDTO) new RecipeDetailsDTO().setNutrition(nutritionDTO).setId(id).setTitle(title);
    }

    // The sample with a nutrient without a name among the recipe's nutrients and among flour's. It is in kcal, so the calories would change if it counted.
    public static RecipeDetailsDTO getSampleWithNamelessNutrients(int id, String title) {
        final RecipeDetailsDTO recipe = getSingleSample(id, title);
        final NutritionUnitDTO nameless = new NutritionUnitDTO().setAmount(BigDecimal.valueOf(100)).setUnit("kcal");

        final NutritionDTO nutrition = recipe.getNutrition();
        nutrition.setNutrients(Stream.concat(nutrition.getNutrients().stream(), Stream.of(nameless)).toList());
        final IngredientDTO flour = nutrition.getIngredients().getFirst();
        flour.setNutrients(Stream.concat(flour.getNutrients().stream(), Stream.of(nameless)).toList());

        return recipe;
    }

    // The sample with no amount on the recipe's Calories nutrient or on flour's.
    public static RecipeDetailsDTO getSampleWithCaloriesWithoutAmount(int id, String title) {
        final RecipeDetailsDTO recipe = getSingleSample(id, title);

        final NutritionDTO nutrition = recipe.getNutrition();
        nutrition.getNutrients().getFirst().setAmount(null);
        nutrition.getIngredients().getFirst().getNutrients().getFirst().setAmount(null);

        return recipe;
    }

    // A page of a search as Spoonacular answers it, without the recipes.
    public static String spoonacularPage(int offset, int number, int totalResults) {
        return """
                {"results": [], "offset": %d, "number": %d, "totalResults": %d}
                """.formatted(offset, number, totalResults);
    }
}
