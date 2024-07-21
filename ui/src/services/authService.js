import { login } from 'src/services/apiService'

export const userLogin = async (username, password) => {
  const response = await login(username, password)
  localStorage.setItem('user', JSON.stringify(response.data))
  return await login(username, password)
}

export const userLogout = async () => {
  localStorage.removeItem('user')
}

export const currentUser = async () => {
  const storedUser = localStorage.getItem('user')
  return storedUser ?? JSON.parse(storedUser)
}

export const isLoggedIn = async () => {
  return !!(await currentUser())
}

export const authHeader = () => {
  const user = currentUser()
  return (user && user.token) ?? { Authorization: 'Bearer ' + user.token }
}
