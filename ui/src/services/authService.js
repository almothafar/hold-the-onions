import { login } from 'src/services/apiService'

// Only the token is kept: the password never reaches localStorage.
const TOKEN_KEY = 'token'

// Earlier versions kept the whole login response under 'user', password included. Runs once, when the app loads.
localStorage.removeItem('user')

export const userLogin = async (username, password) => {
  const response = await login(username, password)
  localStorage.setItem(TOKEN_KEY, response.data.token)
}

export const userLogout = async () => {
  localStorage.removeItem(TOKEN_KEY)
}

// Still a promise, because App and RequireAuth wait on it.
export const isLoggedIn = async () => !!localStorage.getItem(TOKEN_KEY)

export const authHeader = () => {
  const token = localStorage.getItem(TOKEN_KEY)
  return token ? { Authorization: `Bearer ${token}` } : {}
}
