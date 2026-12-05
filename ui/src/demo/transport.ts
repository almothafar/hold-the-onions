import { AxiosError, type AxiosAdapter, type InternalAxiosRequestConfig } from 'axios'
import { DEMO_PASSWORD, DEMO_USERNAME } from 'src/demo/mode'
import { demoJokes, demoRecipes, demoTrivia, type DemoRecipe } from 'src/demo/recipes'
import type { Nutrient, PaginatedResponse, ProblemDetails, Recipe } from 'src/services/types'

// The gateway and the api, stood in for in the browser: the demo build gives this to apiService's axios instance as its
// transport, so every call the UI makes is answered here, from the made-up recipes, and nothing leaves the page. It answers
// as they do (src/services/types.ts), so when their answers change, this changes with them.

// Stands in for the refresh cookie, so a reload keeps the login, as the cookie does.
const LOGGED_IN = 'hold-the-onions-demo-login'

// How long the gateway seems to take to answer, so the page's loaders show as they would.
const ANSWER_DELAY_MS = 300

// A recipe as the api answers it. Its RecipeDetailsDTO works out calories from the recipe's nutrients and calculated
// calories from its ingredients' each time it answers, so they follow whatever ingredients are left; a calories amount
// that isn't known makes the sum unknown.
const sumOfCalories = (nutrients: Nutrient[]) => {
  const amounts = nutrients
    .filter((nutrient) => nutrient.name?.toLowerCase() === 'calories')
    .map((nutrient) => nutrient.amount)
  return amounts.some((amount) => amount === undefined)
    ? undefined
    : amounts.reduce<number>((sum, amount) => sum + (amount ?? 0), 0)
}

const answered = ({ recipe }: DemoRecipe): Recipe => ({
  ...recipe,
  calories: recipe.nutrition?.nutrients && sumOfCalories(recipe.nutrition.nutrients),
  calculatedCalories:
    recipe.nutrition?.ingredients &&
    sumOfCalories(recipe.nutrition.ingredients.flatMap((ingredient) => ingredient.nutrients ?? [])),
})

// Spoonacular matches a search loosely. Here every word of it has to be in the recipe's title or one of its
// ingredients' names, as written or without a plural's -s or -es.
const found = ({ recipe }: DemoRecipe, query: string) => {
  const text = [recipe.title, ...(recipe.nutrition?.ingredients ?? []).map((item) => item.name)]
    .join(' ')
    .toLowerCase()
  return query
    .toLowerCase()
    .split(/\s+/)
    .filter(Boolean)
    .every((word) =>
      [word, word.replace(/es$/, ''), word.replace(/s$/, '')].some(
        (form) => form && text.includes(form),
      ),
    )
}

// The sorts the search offers, by the value each sorts on.
const sortValues: Record<string, (recipe: Recipe) => number> = {
  calories: (recipe) => recipe.calories ?? 0,
  healthiness: (recipe) => recipe.healthScore ?? 0,
  time: (recipe) => recipe.readyInMinutes ?? 0,
}

type Params = Record<string, unknown>

const text = (value: unknown) => (typeof value === 'string' ? value : '')
const number = (value: unknown, otherwise: number) =>
  value === undefined || value === '' ? otherwise : Number(value)

class Refused extends Error {
  readonly status: number
  readonly detail: string

  constructor(status: number, detail: string) {
    super(detail)
    this.status = status
    this.detail = detail
  }
}

// A page of a search, as the api answers it; a search that finds nothing still has its first page.
const search = (params: Params): PaginatedResponse<Recipe> => {
  const query = text(params.query)
  if (!query.trim()) {
    throw new Refused(400, 'Missing required parameter: "query"')
  }
  const pageNo = number(params.pageNo, 1)
  const pageSize = number(params.pageSize, 10)
  const mealType = text(params.mealType)
  const minCalories = number(params.minCalories, 0)
  const maxCalories = number(params.maxCalories, Infinity)
  const sortValue = sortValues[text(params.sortBy)]
  const direction = params.sortOrder === 'desc' ? -1 : 1

  const recipes = demoRecipes
    .filter((demo) => found(demo, query) && (!mealType || demo.mealType === mealType))
    .map(answered)
    .filter(({ calories = 0 }) => calories >= minCalories && calories <= maxCalories)
  if (sortValue) {
    recipes.sort((a, b) => direction * (sortValue(a) - sortValue(b)))
  }
  return {
    result: recipes.slice((pageNo - 1) * pageSize, pageNo * pageSize),
    pageNo,
    pageSize,
    total: recipes.length,
    lastPageNo: Math.max(1, Math.ceil(recipes.length / pageSize)),
  }
}

// A recipe's details, without the excluded ingredients, matched ignoring case; an ingredient without a name stays.
const details = (id: number, params: Params): Recipe => {
  const demo = demoRecipes.find(({ recipe }) => recipe.id === id)
  if (!demo) {
    throw new Refused(404, `There is no recipe with the id ${id}`)
  }
  const excluded = new Set(
    (Array.isArray(params.excludeIngredients) ? params.excludeIngredients : []).map((name) =>
      String(name).toLowerCase(),
    ),
  )
  const { nutrition } = demo.recipe
  if (!excluded.size || !nutrition?.ingredients) {
    return answered(demo)
  }
  const ingredients = nutrition.ingredients.filter(
    (ingredient) => !ingredient.name || !excluded.has(ingredient.name.toLowerCase()),
  )
  return answered({ ...demo, recipe: { ...demo.recipe, nutrition: { ...nutrition, ingredients } } })
}

const pick = (list: string[]) => list[Math.floor(Math.random() * list.length)]

const accessToken = () => ({ accessToken: 'demo-access-token', expiresIn: 900 })

// What the gateway or the api would answer to the call, or throws Refused for an answer that isn't a 200.
const answer = (config: InternalAxiosRequestConfig): unknown => {
  const call = `${config.method?.toUpperCase()} ${config.url}`
  const params: Params = config.params ?? {}
  if (call === 'POST /auth/login') {
    const { username, password } = JSON.parse(String(config.data ?? '{}'))
    if (username !== DEMO_USERNAME || password !== DEMO_PASSWORD) {
      throw new Refused(401, 'Wrong username or password')
    }
    localStorage.setItem(LOGGED_IN, 'yes')
    return accessToken()
  }
  if (call === 'POST /auth/refresh') {
    if (!localStorage.getItem(LOGGED_IN)) {
      throw new Refused(401, 'The login has ended')
    }
    return accessToken()
  }
  if (call === 'POST /auth/logout') {
    localStorage.removeItem(LOGGED_IN)
    return ''
  }
  if (call === 'GET /jokes/random') return pick(demoJokes)
  if (call === 'GET /trivia/random') return pick(demoTrivia)
  if (call === 'GET /recipes') return search(params)
  const recipe = /^GET \/recipes\/(\d+)$/.exec(call)
  if (recipe) return details(Number(recipe[1]), params)
  throw new Refused(404, `Nothing answers ${call} in the demo`)
}

const statusTitles: Record<number, string> = {
  400: 'Bad Request',
  401: 'Unauthorized',
  404: 'Not Found',
}

// The transport for a demo build: each call answered after the given delay, a failure as an axios error carrying the
// problem details the gateway and the api answer with, as a real failed call does.
export const createDemoTransport =
  (delayMs: number): AxiosAdapter =>
  async (config) => {
    await new Promise((resolve) => setTimeout(resolve, delayMs))
    try {
      return { data: answer(config), status: 200, statusText: 'OK', headers: {}, config }
    } catch (error) {
      if (!(error instanceof Refused)) {
        throw error
      }
      const data: ProblemDetails = {
        status: error.status,
        title: statusTitles[error.status],
        detail: error.detail,
      }
      const response = { data, status: error.status, statusText: '', headers: {}, config }
      throw new AxiosError(
        `Request failed with status code ${error.status}`,
        AxiosError.ERR_BAD_REQUEST,
        config,
        null,
        response,
      )
    }
  }

export const demoTransport = createDemoTransport(ANSWER_DELAY_MS)
