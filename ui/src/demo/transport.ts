import { AxiosError, type AxiosAdapter, type InternalAxiosRequestConfig } from 'axios'
import { DEMO_PASSWORD, DEMO_USERNAME } from 'src/demo/mode'
import { demoJokes, demoRecipes, demoTrivia, type DemoRecipe } from 'src/demo/recipes'
import {
  LOGIN_URL,
  LOGOUT_URL,
  RANDOM_JOKE_URL,
  RANDOM_TRIVIA_URL,
  RECIPE_DETAILS_URL,
  REFRESH_URL,
  SEARCH_RECIPE_URL,
} from 'src/services/paths'
import type {
  Nutrient,
  PaginatedResponse,
  ProblemDetails,
  Recipe,
  SearchOptions,
} from 'src/services/types'

// The gateway and the api, stood in for in the browser: the demo build gives this to apiService's axios instance as its
// transport, so every call the UI makes is answered here, from the made-up recipes, and nothing leaves the page. It
// answers those calls as the gateway and the api do (src/services/types.ts), so when their answers change, this changes
// with them.

// Stands in for the refresh cookie, so a reload keeps the login, as the cookie does.
const LOGGED_IN = 'hold-the-onions-demo-login'

// The one access token the demo gives out.
const ACCESS_TOKEN = 'demo-access-token'

// How long the gateway seems to take to answer, so the page's loaders show as they would.
const ANSWER_DELAY_MS = 300

// What the gateway says when it refuses a call, word for word (LoginController, ProblemDetailsEntryPoint).
const BLANK_LOGIN = 'A login needs a username and a password'
const WRONG_LOGIN = 'Wrong username or password'
const LOGIN_ENDED = 'The login has ended: log in again'
const NO_TOKEN = 'Log in first: this path needs an access token'
const BAD_TOKEN = 'The access token is not valid, or has expired: log in again'

// The total of the Calories amounts among these nutrients, matched ignoring case, as the api's RecipeDetailsDTO adds
// them up: unknown when any of them is.
const sumOfCalories = (nutrients: Nutrient[]) => {
  const amounts = nutrients
    .filter((nutrient) => nutrient.name?.toLowerCase() === 'calories')
    .map((nutrient) => nutrient.amount)
  return amounts.some((amount) => amount === undefined)
    ? undefined
    : amounts.reduce<number>((sum, amount) => sum + (amount ?? 0), 0)
}

// A recipe as the api answers it: its RecipeDetailsDTO works out the calories from the recipe's nutrients, and the
// calculated calories from its ingredients' nutrients, each time it answers. Excluding ingredients changes only the
// calculated calories.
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
  const searchable = [
    recipe.title,
    ...(recipe.nutrition?.ingredients ?? []).map((item) => item.name),
  ]
    .join(' ')
    .toLowerCase()
  return query
    .toLowerCase()
    .split(/\s+/)
    .filter(Boolean)
    .every((word) =>
      [word, word.replace(/es$/, ''), word.replace(/s$/, '')].some(
        (form) => form && searchable.includes(form),
      ),
    )
}

// The sorts the search offers, by the value each sorts on.
const sortValues: Record<string, (recipe: Recipe) => number> = {
  calories: (recipe) => recipe.calories ?? 0,
  healthiness: (recipe) => recipe.healthScore ?? 0,
  time: (recipe) => recipe.readyInMinutes ?? 0,
}

// The parameters apiService sends, by the names it sends them under: renaming one there fails the type check here.
type Params = {
  [name in keyof SearchOptions | 'query' | 'pageNo' | 'pageSize' | 'excludeIngredients']?: unknown
}

// A parameter's value, as a string or as a number, or what stands in for it when it wasn't sent.
const stringParam = (value: unknown) => (typeof value === 'string' ? value : '')
const numberParam = (value: unknown, otherwise: number) =>
  value === undefined || value === '' ? otherwise : Number(value)

// A call answered with a status that isn't a success, and the reason the gateway or the api gives.
class Refused extends Error {
  readonly status: number
  readonly detail: string

  constructor(status: number, detail: string) {
    super(detail)
    this.status = status
    this.detail = detail
  }
}

// A call answered with a success.
interface Answer {
  status: 200 | 204
  data: unknown
}

const ok = (data: unknown): Answer => ({ status: 200, data })

const accessToken = () => ({ accessToken: ACCESS_TOKEN, expiresIn: 900 })

const isBlank = (value: unknown) => typeof value !== 'string' || !value.trim()

// A login, which only the demo's username and password pass.
const login = (body: unknown): Answer => {
  const { username, password } = JSON.parse(String(body ?? '{}'))
  if (isBlank(username) || isBlank(password)) {
    throw new Refused(400, BLANK_LOGIN)
  }
  if (username !== DEMO_USERNAME || password !== DEMO_PASSWORD) {
    throw new Refused(401, WRONG_LOGIN)
  }
  localStorage.setItem(LOGGED_IN, 'yes')
  return ok(accessToken())
}

// The gateway lets a call through to a path that isn't public only with an access token it gave out, for a login that
// hasn't ended.
const checkAccessToken = ({ headers }: InternalAxiosRequestConfig) => {
  const authorization = headers?.Authorization
  if (!authorization) {
    throw new Refused(401, NO_TOKEN)
  }
  if (authorization !== `Bearer ${ACCESS_TOKEN}` || !localStorage.getItem(LOGGED_IN)) {
    throw new Refused(401, BAD_TOKEN)
  }
}

// A page of a search, as the api answers it; a search that finds nothing still has its first page.
const search = (params: Params): PaginatedResponse<Recipe> => {
  const query = stringParam(params.query)
  if (!query.trim()) {
    throw new Refused(400, 'Missing required parameter: "query"')
  }
  const pageNo = numberParam(params.pageNo, 1)
  const pageSize = numberParam(params.pageSize, 10)
  const mealType = stringParam(params.mealType)
  const minCalories = numberParam(params.minCalories, 0)
  const maxCalories = numberParam(params.maxCalories, Infinity)
  const sortValue = sortValues[stringParam(params.sortBy)]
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

// The id in a recipe's details path, or undefined for any other path.
const detailsId = (url: string) => {
  const id = Number(/\/(\d+)$/.exec(url)?.[1])
  return Number.isInteger(id) && url === RECIPE_DETAILS_URL(id) ? id : undefined
}

// What the gateway or the api would answer to the call, or throws Refused for an answer that isn't a success.
const answer = (config: InternalAxiosRequestConfig): Answer => {
  const { method = 'get', url = '' } = config
  const call = `${method.toUpperCase()} ${url}`
  const params: Params = config.params ?? {}
  if (call === `POST ${LOGIN_URL}`) {
    return login(config.data)
  }
  if (call === `POST ${REFRESH_URL}`) {
    if (!localStorage.getItem(LOGGED_IN)) {
      throw new Refused(401, LOGIN_ENDED)
    }
    return ok(accessToken())
  }
  if (call === `POST ${LOGOUT_URL}`) {
    localStorage.removeItem(LOGGED_IN)
    return { status: 204, data: '' }
  }
  if (call === `GET ${RANDOM_JOKE_URL}`) return ok(pick(demoJokes))
  if (call === `GET ${RANDOM_TRIVIA_URL}`) return ok(pick(demoTrivia))
  const id = detailsId(url)
  if (call === `GET ${SEARCH_RECIPE_URL}` || (method.toUpperCase() === 'GET' && id !== undefined)) {
    checkAccessToken(config)
    return ok(id === undefined ? search(params) : details(id, params))
  }
  throw new Refused(404, `Nothing answers ${call} in the demo`)
}

// The reason phrase of each status the demo answers with, which is also a problem's title.
const reasonPhrases: Record<number, string> = {
  200: 'OK',
  204: 'No Content',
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
      const { status, data } = answer(config)
      return { data, status, statusText: reasonPhrases[status], headers: {}, config }
    } catch (error) {
      if (!(error instanceof Refused)) {
        throw error
      }
      const data: ProblemDetails = {
        status: error.status,
        title: reasonPhrases[error.status],
        detail: error.detail,
      }
      const response = {
        data,
        status: error.status,
        statusText: reasonPhrases[error.status],
        headers: {},
        config,
      }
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
