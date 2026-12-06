// What the api answers, as its DTOs in api/src/main/java/com/almothafar/yum/api/dto and model/ write it, and the search
// options a recipe search sends it. The api leaves out a field that is null rather than sending null, so every field it
// can't promise is optional here.

// A named amount, such as Calories or Fat, an ingredient's amount, or a recipe's weight: the api's NutritionUnitDTO.
export interface Nutrient {
  name?: string
  amount?: number
  unit?: string
  percentOfDailyNeeds?: number
}

// One item of a recipe, with its own nutrients.
export interface Ingredient extends Nutrient {
  id: number
  nutrients?: Nutrient[]
}

export interface Nutrition {
  nutrients?: Nutrient[]
  properties?: Nutrient[]
  ingredients?: Ingredient[]
  weight?: Nutrient
}

// A recipe, as a recipe search and the recipe details both answer it: the api's RecipeDetailsDTO. Calories are
// Spoonacular's own; calculated calories add up the ingredients' calories, leaving out any excluded ingredients. Either
// is missing when a calories amount it would add up is unknown.
export interface Recipe {
  id: number
  title?: string
  image?: string
  servings?: number
  readyInMinutes?: number
  cookingMinutes?: number
  preparationMinutes?: number
  healthScore?: number
  rating?: number
  price?: number
  glutenFree?: boolean
  // The website the recipe comes from, and the recipe's page there.
  sourceName?: string
  sourceUrl?: string
  nutrition?: Nutrition
  calories?: number
  calculatedCalories?: number
}

// One page of a recipe search. Page numbers start at 1. The results are Spoonacular's, passed on as they came.
export interface PaginatedResponse<T> {
  result?: T[]
  pageNo: number
  pageSize: number
  total: number
  lastPageNo: number
}

// The search options a recipe search sends, by the api's parameter names.
export interface SearchOptions {
  sortBy?: string
  sortOrder?: 'asc' | 'desc'
  mealType?: string
  minCalories?: string
  maxCalories?: string
}

// The body of every failure the api and the gateway answer, RFC 9457's problem details: the status, its title and, where
// there is one, the reason as its detail. The UI shows its own words for a failure, chosen by the status, so it reads
// none of this yet.
export interface ProblemDetails {
  type?: string
  title?: string
  status?: number
  detail?: string
  instance?: string
}
