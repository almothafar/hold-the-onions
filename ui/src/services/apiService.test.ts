import type { AxiosAdapter, CreateAxiosDefaults, InternalAxiosRequestConfig } from 'axios'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import {
  fetchJoke,
  fetchRecipeDetails,
  fetchTrivia,
  login,
  logout,
  refresh,
  searchRecipe,
} from 'src/services/apiService'
import { hasLoginEnded, userLogin, userLogout } from 'src/services/authService'
import type { ProblemDetails } from 'src/services/types'

// The gateway, faked at axios' transport: every request apiService sends lands here and gets a 200, empty but for a
// login or a refresh, which get an access token. A test can have the next requests refused instead, in order.
const gateway = vi.hoisted(() => ({
  requests: [] as InternalAxiosRequestConfig[],
  refusals: [] as (number | undefined)[],
  uriOf: (() => '') as (config: InternalAxiosRequestConfig) => string,
}))

vi.mock('axios', async (importOriginal) => {
  const { default: axios, AxiosError } = await importOriginal<typeof import('axios')>()
  gateway.uriOf = (config) => axios.getUri(config)
  const tokens: Record<string, string> = {
    '/auth/login': 'token-from-login',
    '/auth/refresh': 'token-from-refresh',
  }
  const adapter: AxiosAdapter = async (config) => {
    gateway.requests.push(config)
    const refusal = gateway.refusals.shift()
    if (refusal) {
      const response = {
        data: { status: refusal } satisfies ProblemDetails,
        status: refusal,
        statusText: '',
        headers: {},
        config,
      }
      throw new AxiosError(
        `Request failed with status code ${refusal}`,
        'ERR_BAD_REQUEST',
        config,
        null,
        response,
      )
    }
    const token = config.url && tokens[config.url]
    const data = token ? { accessToken: token, expiresIn: 900 } : {}
    return { data, status: 200, statusText: 'OK', headers: {}, config }
  }
  return {
    default: {
      ...axios,
      create: (config?: CreateAxiosDefaults) => axios.create({ ...config, adapter }),
    },
  }
})

const lastRequest = () => {
  const request = gateway.requests.at(-1)
  if (!request) {
    throw new Error('Nothing was sent')
  }
  return request
}

const sentAuthorization = () => lastRequest().headers.get('Authorization')

// The path and query as the browser sends them.
const sentUri = () => gateway.uriOf(lastRequest())

// What was sent, in order: method and path, with the Authorization header when there was one.
const sent = () =>
  gateway.requests.map((request) =>
    [request.method?.toUpperCase(), request.url, request.headers.get('Authorization')]
      .filter(Boolean)
      .join(' '),
  )

const callsThatNeedALogin: [string, string, () => Promise<unknown>][] = [
  ['a recipe search', '/recipes', () => searchRecipe('honey')],
  ['recipe details', '/recipes/42', () => fetchRecipeDetails(42, ['honey'])],
]

describe('apiService', () => {
  beforeEach(() => {
    gateway.requests = []
    gateway.refusals = []
  })

  // The login lives in memory, in authService; logging out clears it between tests.
  afterEach(async () => {
    gateway.refusals = []
    await userLogout()
  })

  it.each(callsThatNeedALogin)(
    'sends the logged-in user’s token with %s',
    async (_, path, call) => {
      await userLogin('tester', 'secret1')

      await call()

      expect(sentAuthorization()).toBe('Bearer token-from-login')
    },
  )

  it('logs in by sending the username and password to the gateway as JSON', async () => {
    const answer = await login('tester', 'secret1')

    const request = lastRequest()
    expect(request.method).toBe('post')
    expect(sentUri()).toBe('/api/auth/login')
    expect(JSON.parse(request.data)).toEqual({ username: 'tester', password: 'secret1' })
    expect(sentAuthorization()).toBeUndefined()
    expect(answer).toEqual({ accessToken: 'token-from-login', expiresIn: 900 })
  })

  // The browser sends the refresh cookie itself; scripts can't read it.
  it('asks the gateway to swap the refresh cookie, sending nothing else', async () => {
    const answer = await refresh()

    const request = lastRequest()
    expect(request.method).toBe('post')
    expect(sentUri()).toBe('/api/auth/refresh')
    expect(request.data).toBeUndefined()
    expect(sentAuthorization()).toBeUndefined()
    expect(answer).toEqual({ accessToken: 'token-from-refresh', expiresIn: 900 })
  })

  it('asks the gateway to log out', async () => {
    await logout()

    const request = lastRequest()
    expect(request.method).toBe('post')
    expect(sentUri()).toBe('/api/auth/logout')
  })

  // An access token lasts minutes: the refresh cookie gets a new one, and the call goes again with it.
  it.each(callsThatNeedALogin)(
    'refreshes once and sends %s again when the gateway refuses the token',
    async (_, path, call) => {
      await userLogin('tester', 'secret1')
      gateway.requests = []
      gateway.refusals = [401]

      await call()

      expect(sent()).toEqual([
        `GET ${path} Bearer token-from-login`,
        'POST /auth/refresh',
        `GET ${path} Bearer token-from-refresh`,
      ])
    },
  )

  it('gives up when the gateway refuses the new token too, without refreshing again', async () => {
    await userLogin('tester', 'secret1')
    gateway.requests = []
    gateway.refusals = [401, undefined, 401]

    await expect(searchRecipe('honey')).rejects.toMatchObject({ response: { status: 401 } })

    expect(sent()).toEqual([
      'GET /recipes Bearer token-from-login',
      'POST /auth/refresh',
      'GET /recipes Bearer token-from-refresh',
    ])
  })

  it('ends the login when the gateway refuses the refresh', async () => {
    await userLogin('tester', 'secret1')
    gateway.requests = []
    gateway.refusals = [401, 401]

    await expect(searchRecipe('honey')).rejects.toMatchObject({ response: { status: 401 } })

    expect(sent()).toEqual(['GET /recipes Bearer token-from-login', 'POST /auth/refresh'])
    expect(hasLoginEnded()).toBe(true)
  })

  // The gateway ends a login whose refresh cookie is used twice.
  it('refreshes once when two calls are refused at the same time', async () => {
    await userLogin('tester', 'secret1')
    gateway.requests = []
    gateway.refusals = [401, 401]

    await Promise.all([searchRecipe('honey'), fetchRecipeDetails(42)])

    expect(sent().filter((request) => request === 'POST /auth/refresh')).toHaveLength(1)
    expect(sent().slice(-2)).toEqual(
      expect.arrayContaining([
        'GET /recipes Bearer token-from-refresh',
        'GET /recipes/42 Bearer token-from-refresh',
      ]),
    )
  })

  // A timeout or a 429 on the refresh says nothing about the login: the call fails as the refresh did, for the page to
  // show.
  it('fails as the refresh did, and keeps the login, when the refresh fails otherwise than refused', async () => {
    await userLogin('tester', 'secret1')
    gateway.requests = []
    gateway.refusals = [401, 429]

    await expect(searchRecipe('honey')).rejects.toMatchObject({ response: { status: 429 } })

    expect(sent()).toEqual(['GET /recipes Bearer token-from-login', 'POST /auth/refresh'])
    expect(hasLoginEnded()).toBe(false)
  })

  // Sent after a logout, a refused call refreshing would log you back in.
  it('asks for no refresh when a call sent logged out is refused', async () => {
    gateway.refusals = [401]

    await expect(searchRecipe('honey')).rejects.toMatchObject({ response: { status: 401 } })

    expect(sent()).toEqual(['GET /recipes'])
    expect(hasLoginEnded()).toBe(false)
  })

  it.each([
    ['another failure', 502],
    ['a refused login', 401],
  ])('asks for no refresh after %s', async (_, status) => {
    gateway.refusals = [status]

    await expect(login('tester', 'wrong-password')).rejects.toMatchObject({ response: { status } })

    expect(sent()).toEqual(['POST /auth/login'])
  })

  it('asks for no refresh when a search fails otherwise', async () => {
    await userLogin('tester', 'secret1')
    gateway.requests = []
    gateway.refusals = [502]

    await expect(searchRecipe('honey')).rejects.toMatchObject({ response: { status: 502 } })

    expect(sent()).toEqual(['GET /recipes Bearer token-from-login'])
  })

  // What the login page shows: the gateway routes it without a token.
  it.each([
    ['/api/trivia/random', fetchTrivia],
    ['/api/jokes/random', fetchJoke],
  ])('asks for %s', async (path, call) => {
    await call()

    expect(sentUri()).toBe(path)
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
