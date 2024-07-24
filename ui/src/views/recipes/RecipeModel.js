import PropTypes from 'prop-types'

const NutritionUnit = PropTypes.shape({
  amount: PropTypes.number,
  name: PropTypes.string,
  unit: PropTypes.string,
})

const Ingredient = PropTypes.shape({
  amount: PropTypes.number,
  name: PropTypes.string,
  unit: PropTypes.string,
  nutrients: PropTypes.arrayOf(NutritionUnit),
})

const RecipeModel = PropTypes.shape({
  id: PropTypes.number,
  image: PropTypes.string,
  title: PropTypes.string,
  calories: PropTypes.number,
  calculatedCalories: PropTypes.number,
  rating: PropTypes.number,
  readyInMinutes: PropTypes.number,
  cookingMinutes: PropTypes.number,
  preparationMinutes: PropTypes.number,
  servings: PropTypes.number,
  glutenFree: PropTypes.bool,
  nutrition: PropTypes.shape({
    ingredients: PropTypes.arrayOf(Ingredient),
    nutrients: PropTypes.arrayOf(NutritionUnit),
    properties: PropTypes.arrayOf(NutritionUnit),
  }),
})
export default RecipeModel
