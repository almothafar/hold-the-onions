import axios from 'axios'
import { beforeEach, describe, expect, it } from 'vitest'
import { DEMO_PASSWORD, DEMO_USERNAME } from 'src/demo/mode'
import { demoRecipes } from 'src/demo/recipes'
import { createDemoTransport } from 'src/demo/transport'
import { statusOf } from 'src/services/failureMessage'
import type { PaginatedResponse, Recipe } from 'src/services/types'

// The demo's gateway, called as apiService calls the real one, without the delay.
const gateway = axios.create({ baseURL: '/api', adapter: createDemoTransport(0) })

const search = async (params: Record<string, unknown>) =>
  (await gateway.get<PaginatedResponse<Recipe>>('/recipes', { params })).data

const details = async (id: number, excludeIngredients?: string[]) =>
  (await gateway.get<Recipe>(`/recipes/${id}`, { params: { excludeIngredients } })).data

const titles = (page: PaginatedResponse<Recipe>) => page.result?.map((recipe) => recipe.title)

const failure = (call: Promise<unknown>) => call.then(() => 'answered', statusOf)

describe('the demo transport', () => {
  beforeEach(() => localStorage.clear())

  it('logs in with the demo login only, and keeps the login until a logout', async () => {
    expect(await failure(gateway.post('/auth/login', { username: 'me', password: 'secret' }))).toBe(
      401,
    )
    expect(await failure(gateway.post('/auth/refresh'))).toBe(401)

    const login = await gateway.post('/auth/login', {
      username: DEMO_USERNAME,
      password: DEMO_PASSWORD,
    })
    expect(login.data).toEqual({ accessToken: expect.any(String), expiresIn: 900 })
    expect((await gateway.post('/auth/refresh')).data).toEqual(login.data)

    await gateway.post('/auth/logout')
    expect(await failure(gateway.post('/auth/refresh'))).toBe(401)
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
    expect(await failure(search({ query: '  ' }))).toBe(400)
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

  it('answers a page at a time', async () => {
    const all = await search({ query: 'e', pageSize: 50 })
    const second = await search({ query: 'e', pageNo: 2, pageSize: 5 })

    expect(second).toMatchObject({ pageNo: 2, pageSize: 5, total: all.total })
    expect(second.lastPageNo).toBe(Math.ceil(all.total / 5))
    expect(second.result).toEqual(all.result?.slice(5, 10))
  })

  it('answers calories and calculated calories as the api works them out', async () => {
    const { result = [] } = await search({ query: 'shakshuka' })
    const ingredientCalories = demoRecipes[0].recipe.nutrition?.ingredients?.map(
      (ingredient) => ingredient.nutrients?.[0].amount ?? 0,
    )

    expect(result[0].calculatedCalories).toBe(
      ingredientCalories?.reduce((sum, value) => sum + value),
    )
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
      (whole.calculatedCalories ?? 0) - (onion?.nutrients?.[0].amount ?? 0),
    )
    // Spoonacular's own calories don't change.
    expect(withoutOnion.calories).toBe(whole.calories)
  })

  it('answers 404 for a recipe it does not have', async () => {
    expect(await failure(details(999))).toBe(404)
  })
})
