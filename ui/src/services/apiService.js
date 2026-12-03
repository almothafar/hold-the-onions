import axios from 'axios'

const API_BASE_URL = '/api'

const RANDOM_JOKE_URL = '/jokes/random'
const RANDOM_TRIVIA_URL = '/trivia/random'
const SEARCH_RECIPE_URL = '/recipes'
const RECIPE_DETAILS_URL = (id) => `/recipes/${id}`
const LOGIN_URL = '/auth/login'
const REFRESH_URL = '/auth/refresh'
const LOGOUT_URL = '/auth/logout'

const apiService = axios.create({
  baseURL: API_BASE_URL,
  timeout: 10000,
})

// What a call that needs a login asks authService for: the access token, and a new one when the gateway refuses it.
// authService hands them over when it loads, rather than this module importing it, so that the two services don't import
// each other and a test that replaces this one replaces it for authService too.
let currentLogin = { accessToken: () => null, renew: async () => false }

export const connectLogin = (login) => {
  currentLogin = login
}

const authorization = () => {
  const token = currentLogin.accessToken()
  return token ? { Authorization: `Bearer ${token}` } : {}
}

// An access token lasts minutes, so a call it no longer opens gets one new token and one more try. A call sent without
// one was sent logged out, and gets no refresh: that would log you back in. A second 401, or a refresh that fails, is
// the caller's to handle.
const withLogin = async (call) => {
  const headers = authorization()
  try {
    return await call(headers)
  } catch (error) {
    if (error.response?.status !== 401 || !headers.Authorization || !(await currentLogin.renew())) {
      throw error
    }
    return call(authorization())
  }
}

export const fetchJoke = async () => {
  const response = await apiService.get(RANDOM_JOKE_URL)
  return response.data
}

export const fetchTrivia = async () => {
  const response = await apiService.get(RANDOM_TRIVIA_URL)
  return response.data
}

export const searchRecipe = async (query, args = {}) => {
  const response = await withLogin((headers) =>
    apiService.get(SEARCH_RECIPE_URL, { params: { query, ...args }, headers }),
  )
  return response.data
}

// A recipe's details, its calculated calories leaving out the excluded ingredients. Each name goes as an
// excludeIngredients parameter of its own, which the api reads as a list; axios would otherwise name them
// excludeIngredients[].
export const fetchRecipeDetails = async (id, excludeIngredients) => {
  const response = await withLogin((headers) =>
    apiService.get(RECIPE_DETAILS_URL(id), {
      params: { excludeIngredients },
      paramsSerializer: { indexes: null },
      headers,
    }),
  )
  return response.data
}

// The gateway checks the username and password itself and answers with an access token: { accessToken, expiresIn }. It
// also sets the refresh cookie, which scripts can't read and the browser sends only to /api/auth.
export const login = async (username, password) => {
  const response = await apiService.post(LOGIN_URL, { username, password })
  return response.data
}

// The refresh cookie swapped for a new access token, as login answers it, and the next cookie. A 401 when the login has
// ended.
export const refresh = async () => {
  const response = await apiService.post(REFRESH_URL)
  return response.data
}

// The gateway ends the login and has the browser forget the refresh cookie.
export const logout = async () => {
  await apiService.post(LOGOUT_URL)
}
