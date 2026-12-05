import type { Recipe } from 'src/services/types'
import chickenTraybake from 'src/demo/photos/chicken-traybake.webp'
import cheeseburger from 'src/demo/photos/cheeseburger.webp'
import chocolateMousse from 'src/demo/photos/chocolate-mousse.webp'
import frenchOnionSoup from 'src/demo/photos/french-onion-soup.webp'
import greekSalad from 'src/demo/photos/greek-salad.webp'
import lemonDrizzleCake from 'src/demo/photos/lemon-drizzle-cake.webp'
import lentilSoup from 'src/demo/photos/lentil-soup.webp'
import mangoLassi from 'src/demo/photos/mango-lassi.webp'
import mintLemonade from 'src/demo/photos/mint-lemonade.webp'
import mushroomRisotto from 'src/demo/photos/mushroom-risotto.webp'
import onionRings from 'src/demo/photos/onion-rings.webp'
import porridge from 'src/demo/photos/porridge.webp'
import roastPotatoes from 'src/demo/photos/roast-potatoes.webp'
import shakshuka from 'src/demo/photos/shakshuka.webp'

// The demo's recipes, made up here. None come from Spoonacular: its terms allow storing nothing it answers beyond a
// recipe's id, title and image URL. Amounts and calories are per serving, as Spoonacular gives them.

// A recipe as the demo keeps it: what the api would answer, but for the calories and calculated calories, which the
// demo transport works out when it answers, as the api does; and the meal type a search can ask for, which the api
// doesn't answer.
export interface DemoRecipe {
  mealType: string
  recipe: Omit<Recipe, 'calories' | 'calculatedCalories'>
}

// An ingredient: its name, its amount and unit, and its calories.
type Item = [name: string, amount: number, unit: string, calories: number]

interface Facts {
  servings: number
  preparationMinutes: number
  cookingMinutes: number
  // Longer than preparing and cooking when the recipe also has to wait, such as a mousse setting in the fridge.
  readyInMinutes?: number
  healthScore: number
  rating: number
  // In cents, per serving.
  price: number
  glutenFree: boolean
}

// A made-up recipe. Its calories are the total of its ingredients' calories, so they start out the same as its
// calculated calories; excluding an ingredient changes only the calculated calories, as it does for Spoonacular's
// recipes. Its other nutrients are given as fat, carbohydrates, protein and sugar.
const recipe = (
  id: number,
  title: string,
  mealType: string,
  image: string,
  facts: Facts,
  items: Item[],
  [fat, carbohydrates, protein, sugar]: [number, number, number, number],
): DemoRecipe => ({
  mealType,
  recipe: {
    id,
    title,
    image,
    ...facts,
    readyInMinutes: facts.readyInMinutes ?? facts.preparationMinutes + facts.cookingMinutes,
    nutrition: {
      nutrients: [
        {
          name: 'Calories',
          amount: items.reduce((sum, [, , , calories]) => sum + calories, 0),
          unit: 'kcal',
        },
        { name: 'Fat', amount: fat, unit: 'g' },
        { name: 'Carbohydrates', amount: carbohydrates, unit: 'g' },
        { name: 'Protein', amount: protein, unit: 'g' },
        { name: 'Sugar', amount: sugar, unit: 'g' },
      ],
      ingredients: items.map(([name, amount, unit, calories], index) => ({
        id: id * 100 + index,
        name,
        amount,
        unit,
        nutrients: [{ name: 'Calories', amount: calories, unit: 'kcal' }],
      })),
    },
  },
})

export const demoRecipes: DemoRecipe[] = [
  recipe(
    1,
    'Red Onion Shakshuka',
    'breakfast',
    shakshuka,
    {
      servings: 2,
      preparationMinutes: 10,
      cookingMinutes: 20,
      healthScore: 72,
      rating: 88,
      price: 145,
      glutenFree: true,
    },
    [
      ['eggs', 2, 'large', 143],
      ['canned tomatoes', 200, 'g', 36],
      ['red onion', 80, 'g', 32],
      ['red bell pepper', 75, 'g', 23],
      ['olive oil', 1, 'tbsp', 119],
      ['cumin', 0.5, 'tsp', 4],
      ['coriander leaves', 5, 'g', 1],
      ['salt', 1, 'g', 0],
    ],
    [23, 18, 16, 11],
  ),
  recipe(
    2,
    'Honey Oat Porridge with Blueberries',
    'breakfast',
    porridge,
    {
      servings: 1,
      preparationMinutes: 2,
      cookingMinutes: 8,
      healthScore: 58,
      rating: 81,
      price: 95,
      glutenFree: false,
    },
    [
      ['rolled oats', 50, 'g', 190],
      ['milk', 200, 'ml', 122],
      ['honey', 1, 'tbsp', 64],
      ['blueberries', 50, 'g', 29],
      ['salt', 0.5, 'g', 0],
    ],
    [8, 68, 14, 33],
  ),
  recipe(
    3,
    'Red Lentil Soup with Caramelised Onions',
    'main course',
    lentilSoup,
    {
      servings: 4,
      preparationMinutes: 15,
      cookingMinutes: 35,
      healthScore: 95,
      rating: 92,
      price: 110,
      glutenFree: true,
    },
    [
      ['red lentils', 60, 'g', 212],
      ['onion', 100, 'g', 40],
      ['carrot', 60, 'g', 25],
      ['olive oil', 1, 'tbsp', 119],
      ['vegetable stock', 300, 'ml', 15],
      ['cumin', 1, 'tsp', 8],
      ['lemon juice', 1, 'tbsp', 3],
      ['salt', 1, 'g', 0],
    ],
    [15, 52, 18, 7],
  ),
  recipe(
    4,
    'Chicken, Potato and Red Onion Traybake',
    'main course',
    chickenTraybake,
    {
      servings: 4,
      preparationMinutes: 15,
      cookingMinutes: 45,
      healthScore: 64,
      rating: 86,
      price: 260,
      glutenFree: true,
    },
    [
      ['chicken thighs', 180, 'g', 380],
      ['potatoes', 200, 'g', 154],
      ['red onion', 80, 'g', 32],
      ['olive oil', 1, 'tbsp', 119],
      ['garlic', 2, 'cloves', 9],
      ['rosemary', 1, 'g', 1],
      ['salt', 1, 'g', 0],
    ],
    [40, 39, 38, 4],
  ),
  recipe(
    5,
    'Mushroom Risotto',
    'main course',
    mushroomRisotto,
    {
      servings: 4,
      preparationMinutes: 10,
      cookingMinutes: 30,
      healthScore: 41,
      rating: 84,
      price: 210,
      glutenFree: true,
    },
    [
      ['arborio rice', 80, 'g', 285],
      ['mushrooms', 120, 'g', 26],
      ['onion', 60, 'g', 24],
      ['butter', 15, 'g', 108],
      ['parmesan', 20, 'g', 79],
      ['vegetable stock', 250, 'ml', 13],
      ['dry white wine', 40, 'ml', 33],
      ['salt', 1, 'g', 0],
    ],
    [18, 70, 16, 3],
  ),
  recipe(
    6,
    'Cheeseburger with Red Onion',
    'main course',
    cheeseburger,
    {
      servings: 1,
      preparationMinutes: 10,
      cookingMinutes: 10,
      healthScore: 28,
      rating: 79,
      price: 320,
      glutenFree: false,
    },
    [
      ['beef patty', 150, 'g', 380],
      ['burger bun', 1, 'piece', 160],
      ['cheddar', 20, 'g', 81],
      ['red onion', 30, 'g', 12],
      ['lettuce', 10, 'g', 2],
      ['tomato', 30, 'g', 5],
      ['ketchup', 1, 'tbsp', 17],
      ['salt', 1, 'g', 0],
    ],
    [38, 36, 40, 9],
  ),
  recipe(
    7,
    'Greek Salad',
    'side dish',
    greekSalad,
    {
      servings: 2,
      preparationMinutes: 15,
      cookingMinutes: 0,
      healthScore: 78,
      rating: 90,
      price: 230,
      glutenFree: true,
    },
    [
      ['tomatoes', 150, 'g', 27],
      ['cucumber', 100, 'g', 15],
      ['red onion', 40, 'g', 16],
      ['feta', 50, 'g', 132],
      ['kalamata olives', 20, 'g', 46],
      ['olive oil', 1, 'tbsp', 119],
      ['dried oregano', 1, 'tsp', 3],
      ['salt', 1, 'g', 0],
    ],
    [31, 12, 10, 7],
  ),
  recipe(
    8,
    'Rosemary Roast Potatoes',
    'side dish',
    roastPotatoes,
    {
      servings: 4,
      preparationMinutes: 10,
      cookingMinutes: 45,
      healthScore: 47,
      rating: 87,
      price: 60,
      glutenFree: true,
    },
    [
      ['potatoes', 250, 'g', 193],
      ['olive oil', 1, 'tbsp', 119],
      ['garlic', 3, 'cloves', 13],
      ['rosemary', 2, 'g', 3],
      ['sea salt', 1, 'g', 0],
    ],
    [14, 46, 5, 2],
  ),
  recipe(
    9,
    'Crispy Onion Rings',
    'side dish',
    onionRings,
    {
      servings: 4,
      preparationMinutes: 15,
      cookingMinutes: 15,
      healthScore: 12,
      rating: 76,
      price: 70,
      glutenFree: false,
    },
    [
      ['onion', 100, 'g', 40],
      ['plain flour', 30, 'g', 109],
      ['egg', 25, 'g', 36],
      ['breadcrumbs', 30, 'g', 119],
      ['sunflower oil', 15, 'ml', 124],
      ['paprika', 0.5, 'tsp', 3],
      ['salt', 1, 'g', 0],
    ],
    [19, 55, 10, 5],
  ),
  recipe(
    10,
    'Lemon Drizzle Cake',
    'dessert',
    lemonDrizzleCake,
    {
      servings: 10,
      preparationMinutes: 20,
      cookingMinutes: 45,
      healthScore: 5,
      rating: 91,
      price: 55,
      glutenFree: false,
    },
    [
      ['self-raising flour', 25, 'g', 87],
      ['caster sugar', 30, 'g', 116],
      ['butter', 22, 'g', 158],
      ['eggs', 20, 'g', 29],
      ['lemon', 15, 'g', 4],
      ['salt', 0.5, 'g', 0],
    ],
    [19, 54, 4, 33],
  ),
  recipe(
    11,
    'Dark Chocolate Mousse',
    'dessert',
    chocolateMousse,
    {
      servings: 4,
      preparationMinutes: 20,
      cookingMinutes: 0,
      readyInMinutes: 140,
      healthScore: 9,
      rating: 93,
      price: 120,
      glutenFree: true,
    },
    [
      ['dark chocolate', 40, 'g', 229],
      ['eggs', 50, 'g', 72],
      ['double cream', 40, 'ml', 179],
      ['caster sugar', 10, 'g', 39],
      ['salt', 0.5, 'g', 0],
    ],
    [41, 30, 7, 25],
  ),
  recipe(
    12,
    'Mango Lassi',
    'drink',
    mangoLassi,
    {
      servings: 2,
      preparationMinutes: 5,
      cookingMinutes: 0,
      healthScore: 35,
      rating: 85,
      price: 80,
      glutenFree: true,
    },
    [
      ['mango', 120, 'g', 72],
      ['plain yogurt', 150, 'g', 92],
      ['milk', 60, 'ml', 37],
      ['honey', 1, 'tsp', 21],
      ['cardamom', 0.2, 'g', 1],
      ['salt', 0.5, 'g', 0],
    ],
    [6, 35, 8, 33],
  ),
  recipe(
    13,
    'Mint Lemonade',
    'drink',
    mintLemonade,
    {
      servings: 4,
      preparationMinutes: 10,
      cookingMinutes: 0,
      healthScore: 15,
      rating: 82,
      price: 40,
      glutenFree: true,
    },
    [
      ['lemon juice', 60, 'ml', 13],
      ['sugar', 25, 'g', 97],
      ['mint leaves', 3, 'g', 2],
      ['water', 250, 'ml', 0],
      ['salt', 0.5, 'g', 0],
    ],
    [0, 29, 0, 27],
  ),
  recipe(
    14,
    'French Onion Soup',
    'main course',
    frenchOnionSoup,
    {
      servings: 4,
      preparationMinutes: 15,
      cookingMinutes: 75,
      healthScore: 33,
      rating: 89,
      price: 190,
      glutenFree: false,
    },
    [
      ['onions', 250, 'g', 100],
      ['butter', 20, 'g', 143],
      ['beef stock', 300, 'ml', 30],
      ['baguette', 40, 'g', 108],
      ['gruyère', 40, 'g', 165],
      ['plain flour', 5, 'g', 18],
      ['thyme', 1, 'g', 1],
      ['salt', 1, 'g', 0],
    ],
    [30, 50, 22, 12],
  ),
]

// Made up too, and kind to every reader, as the api's own filters try to make Spoonacular's.
export const demoJokes = [
  "Why did the onion stay home from the party? It didn't want to make anyone cry.",
  'I told the red lentils a joke. They split.',
  'What do you call a sad strawberry? A blueberry.',
  "The risotto asked for a raise. It said it's the one always stirring things up.",
]

// True, as far as they go.
export const demoTrivia = [
  'Cutting an onion releases a gas that turns into a mild irritant when it reaches the water in your eyes, which is why it makes you cry.',
  'Botanically, a banana is a berry and a strawberry is not.',
  'Peanuts are not nuts but legumes, like peas and lentils.',
  'Orange carrots became common only in the 17th century; before that, most carrots were purple or yellow.',
]
