import axios from 'axios'
import { authHeader } from 'src/services/authService'

const API_BASE_URL = '/api'

const RANDOM_JOKE_URL = '/jokes/random'
const SEARCH_RECIPE_URL = '/recipes'
const RECIPE_DETAILS_URL = (id) => `/recipes/${id}`

const apiService = axios.create({
  baseURL: API_BASE_URL,
  timeout: 10000,
})

const headers = () => {
  const headers = {} // we can add whatever here

  if (authHeader()) {
    return { ...headers, ...authHeader() }
  }
}

export const fetchJoke = async () => {
  try {
    const response = await apiService.get(RANDOM_JOKE_URL)
    return response.data
  } catch (error) {
    throw error
  }
}

export const searchRecipe = async (query, args = {}) => {
  const pageSize = args.pageSize
  const pageNo = args.pageNo

  try {
    const response = await apiService.get(SEARCH_RECIPE_URL, {
      params: { query, pageSize, pageNo },
      headers: headers(),
    })
    return response.data
  } catch (error) {
    throw error
  }
}

export const searchDetails = async (id) => {
  try {
    const response = await apiService.get(RECIPE_DETAILS_URL(id), {
      headers: headers(),
    })
    return response.data
  } catch (error) {
    throw error
  }
}

export const login = async (username, password) => {
  // This is just mock the login
  return Promise.resolve({ data: { username, password, token: 'this-is-mock' } })
}
