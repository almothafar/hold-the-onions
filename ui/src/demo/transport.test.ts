import axios, { isAxiosError } from 'axios'
import { beforeEach, describe, expect, it } from 'vitest'
import { DEMO_PASSWORD, DEMO_USERNAME } from 'src/demo/mode'
import { demoRecipes } from 'src/demo/recipes'
import { createDemoTransport } from 'src/demo/transport'
import {
  LOGIN_URL,
  LOGOUT_URL,
  RECIPE_DETAILS_URL,
  REFRESH_URL,
  SEARCH_RECIPE_URL,
} from 'src/services/paths'
import type { Ingredient, PaginatedResponse, ProblemDetails, Recipe } from 'src/services/types'

// The demo's gateway, called on apiService's paths, without the delay.
const gateway = axios.create({ baseURL: '/api', adapter: createDemoTransport(0) })

const demoLogin = { username: DEMO_USERNAME, password: DEMO_PASSWORD }

// The access token of the login each test starts with.
let accessToken = ''
const withToken = () => ({ Authorization: `Bearer ${accessToken}` })

const search = async (params: Record<string, unknown>) =>
  (
    await gateway.get<PaginatedResponse<Recipe>>(SEARCH_RECIPE_URL, {
      params,
      headers: withToken(),
    })
  ).data

const details = async (id: number, excludeIngredients?: string[]) =>
  (
    await gateway.get<Recipe>(RECIPE_DETAILS_URL(id), {
      params: { excludeIngredients },
      headers: withToken(),
    })
  ).data

const titles = (page: PaginatedResponse<Recipe>) => page.result?.map((recipe) => recipe.title)

const caloriesOf = (ingredient?: Ingredient) =>
  ingredient?.nutrients?.find((nutrient) => nutrient.name === 'Calories')?.amount ?? 0

// The status a call was refused with and the reason given, or 'answered' when it wasn't refused.
const refusal = (call: Promise<unknown>) =>
  call.then(
    () => 'answered',
    (error: unknown) => {
      if (!isAxiosError<ProblemDetails>(error) || !error.response) throw error
      return { status: error.response.status, detail: error.response.data.detail }
    },
  )

describe('the demo transport', () => {
  beforeEach(async () => {
    localStorage.clear()
    accessToken = (await gateway.post<{ accessToken: string }>(LOGIN_URL, demoLogin)).data
      .accessToken
  })

  it('logs in with the demo username and password only, and keeps the login until a logout', async () => {
    await gateway.post(LOGOUT_URL)
    expect(await refusal(gateway.post(LOGIN_URL, { username: 'me', password: 'secret' }))).toEqual({
      status: 401,
      detail: 'Wrong username or password',
    })
    expect(await refusal(gateway.post(REFRESH_URL))).toEqual({
      status: 401,
      detail: 'The login has ended: log in again',
    })

    const login = await gateway.post(LOGIN_URL, demoLogin)
    expect(login.data).toEqual({ accessToken: expect.any(String), expiresIn: 900 })
    expect((await gateway.post(REFRESH_URL)).data).toEqual(login.data)

    const logout = await gateway.post(LOGOUT_URL)
    expect(logout.status).toBe(204)
    expect(await refusal(gateway.post(REFRESH_URL))).toMatchObject({ status: 401 })
  })

  it('refuses a login without a username or a password, as the gateway does', async () => {
    const blank = { status: 400, detail: 'A login needs a username and a password' }
    expect(await refusal(gateway.post(LOGIN_URL, { ...demoLogin, password: '  ' }))).toEqual(blank)
    expect(await refusal(gateway.post(LOGIN_URL, { password: DEMO_PASSWORD }))).toEqual(blank)
  })

  it('answers recipes only with the access token of a login that has not ended', async () => {
    expect(await refusal(gateway.get(SEARCH_RECIPE_URL, { params: { query: 'soup' } }))).toEqual({
      status: 401,
      detail: 'Log in first: this path needs an access token',
    })
    expect(await refusal(search({ query: 'soup' }))).toBe('answered')

    await gateway.post(LOGOUT_URL)
    const ended = {
      status: 401,
      detail: 'The access token is not valid, or has expired: log in again',
    }
    expect(await refusal(search({ query: 'soup' }))).toEqual(ended)
    expect(await refusal(details(1))).toEqual(ended)
  })

  it('finds recipes by a word of their title or of an ingredient, plural or not', async () => {
    const titled = await search({ query: 'risotto' })
    expect(titles(titled)).toEqual(['Mushroom Risotto'])

    // The risotto has onion in it, though its title doesn't say so.
    const onions = await search({ query: 'Onions' })
    expect(titles(onions)).toContain('Mushroom Risotto')
    expect(titles(onions)).toContain('French Onion Soup')
    expect(titles(onions)).not.toContain('Mango Lassi')

    expect(await search({ query: 'pasta' })).toEqual({
      result: [],
      pageNo: 1,
      pageSize: 10,
      total: 0,
      lastPageNo: 1,
    })
  })

  it('refuses a search without text, as the api does', async () => {
    expect(await refusal(search({ query: '  ' }))).toEqual({
      status: 400,
      detail: 'Missing required parameter: "query"',
    })
  })

  it('filters by meal type and calories, and sorts', async () => {
    const drinks = await search({
      query: 'a',
      mealType: 'drink',
      sortBy: 'calories',
      sortOrder: 'desc',
    })
    expect(titles(drinks)).toEqual(['Mango Lassi', 'Mint Lemonade'])

    const light = await search({ query: 'e', maxCalories: '300', sortBy: 'time', sortOrder: 'asc' })
    expect(light.result?.every((recipe) => (recipe.calories ?? Infinity) <= 300)).toBe(true)
    const times = light.result?.map((recipe) => recipe.readyInMinutes ?? 0) ?? []
    expect(times).toEqual([...times].sort((a, b) => a - b))
  })

  it('answers a page at a time, and finds every recipe by its salt, over two of the pages the UI asks for', async () => {
    const all = await search({ query: 'e', pageSize: 50 })
    const second = await search({ query: 'e', pageNo: 2, pageSize: 5 })

    expect(second).toMatchObject({ pageNo: 2, pageSize: 5, total: all.total })
    expect(second.lastPageNo).toBe(Math.ceil(all.total / 5))
    expect(second.result).toEqual(all.result?.slice(5, 10))

    expect(await search({ query: 'salt', pageSize: 12 })).toMatchObject({
      total: demoRecipes.length,
      lastPageNo: 2,
    })
  })

  it('answers calories and calculated calories as the api works them out', async () => {
    const { result = [] } = await search({ query: 'shakshuka' })
    const shakshuka = demoRecipes.find(({ recipe }) => recipe.title === 'Red Onion Shakshuka')
    const ingredientCalories = shakshuka?.recipe.nutrition?.ingredients?.map(caloriesOf) ?? []

    expect(result[0].calculatedCalories).toBe(
      ingredientCalories.reduce((sum, value) => sum + value),
    )
    // The made-up recipes' calories are their ingredients' total, so the two start out the same.
    expect(result[0].calories).toBe(result[0].calculatedCalories)
  })

  it('leaves excluded ingredients out of the details, matched ignoring case, and out of the calculated calories', async () => {
    const whole = await details(9)
    const withoutOnion = await details(9, ['Onion'])

    const onion = whole.nutrition?.ingredients?.find((ingredient) => ingredient.name === 'onion')
    expect(withoutOnion.nutrition?.ingredients?.map((ingredient) => ingredient.name)).not.toContain(
      'onion',
    )
    expect(withoutOnion.calculatedCalories).toBe(
      (whole.calculatedCalories ?? 0) - caloriesOf(onion),
    )
    // Spoonacular's own calories don't change.
    expect(withoutOnion.calories).toBe(whole.calories)
  })

  it('answers 404 for a recipe it does not have', async () => {
    expect(await refusal(details(999))).toEqual({
      status: 404,
      detail: 'There is no recipe with the id 999',
    })
  })
})
