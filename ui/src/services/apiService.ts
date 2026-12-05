import axios from 'axios'
import { isDemo } from 'src/demo/mode'
import { demoTransport } from 'src/demo/transport'
import { statusOf } from 'src/services/failureMessage'
import type { PaginatedResponse, Recipe, SearchOptions } from 'src/services/types'

const API_BASE_URL = '/api'

const RANDOM_JOKE_URL = '/jokes/random'
const RANDOM_TRIVIA_URL = '/trivia/random'
const SEARCH_RECIPE_URL = '/recipes'
const RECIPE_DETAILS_URL = (id: number) => `/recipes/${id}`
const LOGIN_URL = '/auth/login'
const REFRESH_URL = '/auth/refresh'
const LOGOUT_URL = '/auth/logout'

const apiService = axios.create({
  baseURL: API_BASE_URL,
  timeout: 10000,
  // The demo build answers every call in the page, from made-up recipes; every other build sends them to the gateway.
  adapter: isDemo ? demoTransport : undefined,
})

// What a call that needs a login asks authService for: the access token, and a new one when the gateway refuses it.
// authService hands them over when it loads, rather than this module importing it, so that the two services don't import
// each other and a test that replaces this one replaces it for authService too.
export interface CurrentLogin {
  accessToken: () => string | null
  renew: () => Promise<boolean>
}

let currentLogin: CurrentLogin = { accessToken: () => null, renew: async () => false }

export const connectLogin = (login: CurrentLogin) => {
  currentLogin = login
}

type LoginHeaders = { Authorization?: string }

const authorization = (): LoginHeaders => {
  const token = currentLogin.accessToken()
  return token ? { Authorization: `Bearer ${token}` } : {}
}

// An access token lasts minutes, so a call it no longer opens gets one new token and one more try. A call sent without
// one was sent logged out, and gets no refresh: that would log you back in. A second 401, or a refresh that fails, is
// the caller's to handle.
const withLogin = async <T>(call: (headers: LoginHeaders) => Promise<T>): Promise<T> => {
  const headers = authorization()
  try {
    return await call(headers)
  } catch (error) {
    if (statusOf(error) !== 401 || !headers.Authorization || !(await currentLogin.renew())) {
      throw error
    }
    return call(authorization())
  }
}

export const fetchJoke = async (): Promise<string> => {
  const response = await apiService.get<string>(RANDOM_JOKE_URL)
  return response.data
}

export const fetchTrivia = async (): Promise<string> => {
  const response = await apiService.get<string>(RANDOM_TRIVIA_URL)
  return response.data
}

export const searchRecipe = async (
  query: string,
  options: SearchOptions & { pageNo?: number; pageSize?: number } = {},
): Promise<PaginatedResponse<Recipe>> => {
  const response = await withLogin((headers) =>
    apiService.get<PaginatedResponse<Recipe>>(SEARCH_RECIPE_URL, {
      params: { query, ...options },
      headers,
    }),
  )
  return response.data
}

// A recipe's details, its calculated calories leaving out the excluded ingredients. Each name goes as an
// excludeIngredients parameter of its own, which the api reads as a list; axios would otherwise name them
// excludeIngredients[].
export const fetchRecipeDetails = async (
  id: number,
  excludeIngredients?: string[],
): Promise<Recipe> => {
  const response = await withLogin((headers) =>
    apiService.get<Recipe>(RECIPE_DETAILS_URL(id), {
      params: { excludeIngredients },
      paramsSerializer: { indexes: null },
      headers,
    }),
  )
  return response.data
}

// The gateway checks the username and password itself and answers with an access token: { accessToken, expiresIn }. It
// also sets the refresh cookie, which scripts can't read and the browser sends only to /api/auth. The answer is unknown
// here: something other than the gateway, such as a proxy, can answer in its place, so authService checks it.
export const login = async (username: string, password: string): Promise<unknown> => {
  const response = await apiService.post<unknown>(LOGIN_URL, { username, password })
  return response.data
}

// The refresh cookie swapped for a new access token, as login answers it, and the next cookie. A 401 when the login has
// ended.
export const refresh = async (): Promise<unknown> => {
  const response = await apiService.post<unknown>(REFRESH_URL)
  return response.data
}

// The gateway ends the login and has the browser forget the refresh cookie.
export const logout = async (): Promise<void> => {
  await apiService.post(LOGOUT_URL)
}
