import axios from 'axios'
import { authHeader } from 'src/services/authService'

const API_BASE_URL = '/api'

const RANDOM_JOKE_URL = '/jokes/random'
const RANDOM_TRIVIA_URL = '/trivia/random'
const SEARCH_RECIPE_URL = '/recipes'
const RECIPE_DETAILS_URL = (id) => `/recipes/${id}`

const apiService = axios.create({
  baseURL: API_BASE_URL,
  timeout: 10000,
})

export const fetchJoke = async () => {
  const response = await apiService.get(RANDOM_JOKE_URL)
  return response.data
}

export const fetchTrivia = async () => {
  const response = await apiService.get(RANDOM_TRIVIA_URL)
  return response.data
}

export const searchRecipe = async (query, args = {}) => {
  const response = await apiService.get(SEARCH_RECIPE_URL, {
    params: { query, ...args },
    headers: authHeader(),
  })
  return response.data
}

// A recipe's details, its calculated calories leaving out the excluded ingredients. Each name goes as an
// excludeIngredients parameter of its own, which the api reads as a list; axios would otherwise name them
// excludeIngredients[].
export const fetchRecipeDetails = async (id, excludeIngredients) => {
  const response = await apiService.get(RECIPE_DETAILS_URL(id), {
    params: { excludeIngredients },
    paramsSerializer: { indexes: null },
    headers: authHeader(),
  })
  return response.data
}

export const login = async (username, password) => {
  // This is just mock the login
  return Promise.resolve({ data: { username, password, token: 'this-is-mock' } })
}
