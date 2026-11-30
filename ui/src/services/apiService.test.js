import { beforeEach, describe, expect, it, vi } from 'vitest'
import {
  fetchJoke,
  fetchRecipeDetails,
  fetchTrivia,
  login,
  searchRecipe,
} from 'src/services/apiService'
import { userLogin, userLogout } from 'src/services/authService'

// The gateway, faked at axios' transport: every request apiService sends lands here and gets a 200, empty but for a
// login, which gets an access token.
const gateway = vi.hoisted(() => ({ requests: [] }))

vi.mock('axios', async (importOriginal) => {
  const { default: axios } = await importOriginal()
  gateway.uriOf = (config) => axios.getUri(config)
  const adapter = async (config) => {
    gateway.requests.push(config)
    const data =
      config.url === '/auth/login' ? { accessToken: 'token-from-gateway', expiresIn: 900 } : {}
    return { data, status: 200, statusText: 'OK', headers: {}, config }
  }
  return { default: { ...axios, create: (config) => axios.create({ ...config, adapter }) } }
})

const sentAuthorization = () => gateway.requests.at(-1).headers.get('Authorization')

// The path and query as the browser sends them.
const sentUri = () => gateway.uriOf(gateway.requests.at(-1))

describe('apiService', () => {
  beforeEach(() => {
    gateway.requests = []
  })

  it.each([
    ['a recipe search', () => searchRecipe('honey')],
    ['recipe details', () => fetchRecipeDetails(42, ['honey'])],
  ])('sends the logged-in user’s token with %s', async (_, call) => {
    await userLogin('tester', 'secret1')

    await call()

    expect(sentAuthorization()).toBe('Bearer token-from-gateway')
  })

  it('logs in by sending the username and password to the gateway as JSON', async () => {
    const answer = await login('tester', 'secret1')

    const request = gateway.requests.at(-1)
    expect(request.method).toBe('post')
    expect(request.baseURL + request.url).toBe('/api/auth/login')
    expect(JSON.parse(request.data)).toEqual({ username: 'tester', password: 'secret1' })
    expect(sentAuthorization()).toBeUndefined()
    expect(answer).toEqual({ accessToken: 'token-from-gateway', expiresIn: 900 })
  })

  // What the login page shows: the gateway routes it without a token.
  it.each([
    ['/api/trivia/random', fetchTrivia],
    ['/api/jokes/random', fetchJoke],
  ])('asks for %s', async (path, call) => {
    await call()

    const request = gateway.requests.at(-1)
    expect(request.baseURL + request.url).toBe(path)
  })

  it.each([
    [
      ['garlic powder', 'honey'],
      '/api/recipes/42?excludeIngredients=garlic+powder&excludeIngredients=honey',
    ],
    [['honey'], '/api/recipes/42?excludeIngredients=honey'],
    [undefined, '/api/recipes/42'],
  ])('asks for recipe details excluding %j as %s', async (excluded, uri) => {
    await fetchRecipeDetails(42, excluded)

    expect(sentUri()).toBe(uri)
  })

  it('sends no Authorization header when nobody is logged in', async () => {
    await searchRecipe('honey')

    expect(sentAuthorization()).toBeUndefined()
  })

  it('stops sending the token after logout', async () => {
    await userLogin('tester', 'secret1')
    await userLogout()

    await searchRecipe('honey')

    expect(sentAuthorization()).toBeUndefined()
  })
})
