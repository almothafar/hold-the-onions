import { connectLogin, login, logout, refresh } from 'src/services/apiService'

// Earlier versions kept the whole login response under 'user', password included, and then the access token under
// 'token'. Runs once, when the app loads.
localStorage.removeItem('user')
localStorage.removeItem('token')

// The access token lives in memory only, so a reload loses it; the refresh cookie gets a new one.
let accessToken = null
// Whether the login ended on its own, its refresh refused, so that the login page can say so.
let loginEnded = false
let refreshing = null
const listeners = new Set()

const changeLogin = (token, ended = false) => {
  accessToken = token
  loginEnded = ended
  listeners.forEach((listener) => listener())
}

// One refresh at a time, however many ask: the gateway ends a login whose refresh cookie is used twice.
const refreshLogin = () => {
  refreshing ??= refresh()
    .then(
      ({ accessToken: token }) => {
        changeLogin(token)
        return true
      },
      () => false,
    )
    .finally(() => {
      refreshing = null
    })
  return refreshing
}

// A new access token for one the gateway refused. A refused refresh ends the login.
const renewLogin = async () => {
  const renewed = await refreshLogin()
  if (!renewed) {
    changeLogin(null, true)
  }
  return renewed
}

connectLogin({ accessToken: () => accessToken, renew: renewLogin })

// Fails as the gateway's answer does: a 401 for a wrong username or password.
export const userLogin = async (username, password) => {
  const { accessToken: token } = await login(username, password)
  changeLogin(token)
}

// Logged out here whatever the gateway answers. Without its answer, the refresh cookie keeps working until its login runs
// out.
export const userLogout = async () => {
  changeLogin(null)
  try {
    await logout()
  } catch (error) {
    console.error('Error logging out:', error)
  }
}

// With an access token in memory, or with one a refresh gets: after a reload, the refresh cookie restores the login.
export const isLoggedIn = async () => accessToken !== null || refreshLogin()

// For useSyncExternalStore: whether the login has ended on its own, and a way to hear when that changes.
export const hasLoginEnded = () => loginEnded

export const subscribe = (listener) => {
  listeners.add(listener)
  return () => listeners.delete(listener)
}
