import axios from 'axios'

const API_BASE_URL = '/api'

const apiService = axios.create({
  baseURL: API_BASE_URL,
  timeout: 10000,
})

export const fetchJoke = async () => {
  try {
    const response = await apiService.get('/jokes/random')
    return response.data
  } catch (error) {
    throw error
  }
}
