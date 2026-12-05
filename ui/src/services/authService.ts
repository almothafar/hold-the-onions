import { connectLogin, login, logout, refresh } from 'src/services/apiService'
import { statusOf } from 'src/services/failureMessage'

// Earlier versions kept the whole login response under 'user', password included, and then the access token under
// 'token'. Runs once, when the app loads.
localStorage.removeItem('user')
localStorage.removeItem('token')

// The access token lives in memory only, so a reload loses it; the refresh cookie gets a new one.
let accessToken: string | null = null
// Whether the login ended on its own, its refresh refused, so that the login page can say so.
let loginEnded = false
let refreshing: Promise<boolean> | null = null
// The logout on its way to the gateway, if there is one.
let loggingOut: Promise<void> | null = null
// How many times the login has changed here, so that a refresh can tell whether it changed while the refresh was on its
// way.
let changes = 0
const listeners = new Set<() => void>()

const changeLogin = (token: string | null, ended = false) => {
  changes += 1
  accessToken = token
  loginEnded = ended
  listeners.forEach((listener) => listener())
}

// Logins, refreshes and logouts go to the gateway one at a time, across every tab of the app: each sets the refresh
// cookie that the tabs share, the gateway ends a login whose cookie is used twice, and a tab's answer would otherwise
// overwrite or clear what another tab's set meanwhile. Where the browser has no Web Locks (outside HTTPS and localhost),
// they go one at a time within the tab.
const TURNS = 'yum-controller-login'
let lastInTab: Promise<unknown> = Promise.resolve()

const inTurn = <T>(call: () => Promise<T>): Promise<T> => {
  // Missing outside a secure context, though the DOM's types always declare it.
  const locks: LockManager | undefined = navigator.locks
  if (locks) {
    return locks.request(TURNS, () => call())
  }
  const turn = lastInTab.then(() => call())
  lastInTab = turn.catch(() => {})
  return turn
}

// The access token in the gateway's answer. Anything else, such as a page that a proxy answered in its place, fails.
const tokenIn = (answer: unknown): string => {
  const token = (answer as { accessToken?: unknown } | null | undefined)?.accessToken
  if (typeof token !== 'string') {
    throw new Error('The answer carries no access token')
  }
  return token
}

// One refresh at a time, however many ask. Answers whether the gateway refused to refresh the login that is still here,
// and fails as the refresh did when it failed some other way, such as a timeout, a 502 or a 429, which says nothing about
// the login. A logout, or a login, while the refresh is on its way stands, and the refresh's answer is dropped, so that it
// can't log you back in; while a logout is on its way, nothing is refreshed at all.
const refreshLogin = (): Promise<boolean> => {
  if (loggingOut) {
    return Promise.resolve(false)
  }
  if (!refreshing) {
    const changesBefore = changes
    const unchanged = () => changes === changesBefore
    refreshing = inTurn(refresh)
      .then(
        (answer) => {
          if (unchanged()) {
            changeLogin(tokenIn(answer))
          }
          return false
        },
        (error: unknown) => {
          if (statusOf(error) !== 401) {
            throw error
          }
          return unchanged()
        },
      )
      .finally(() => {
        refreshing = null
      })
  }
  return refreshing
}

// A new access token for one the gateway refused. A refused refresh ends the login; one that fails otherwise fails the
// same way here, for the caller to show.
const renewLogin = async (): Promise<boolean> => {
  const refused = await refreshLogin()
  if (refused) {
    changeLogin(null, true)
  }
  return accessToken !== null
}

connectLogin({ accessToken: () => accessToken, renew: renewLogin })

// Fails as the gateway's answer does: a 401 for a wrong username or password.
export const userLogin = async (username: string, password: string): Promise<void> => {
  const answer = await inTurn(() => login(username, password))
  changeLogin(tokenIn(answer))
}

// Logged out here at once, whatever the gateway answers and however long it takes to, so nothing needs to wait for it.
// Without its answer, the refresh cookie keeps working until its login runs out. Settles once the gateway has answered.
export const userLogout = (): Promise<void> => {
  changeLogin(null)
  if (!loggingOut) {
    loggingOut = inTurn(logout)
      .catch((error) => {
        console.error('Error logging out:', error)
      })
      .finally(() => {
        loggingOut = null
      })
  }
  return loggingOut
}

// With an access token in memory, or with one a refresh gets: after a reload, the refresh cookie restores the login,
// unless the gateway refuses it. A refresh that fails some other way, such as a 429 or a timeout, says nothing about the
// login, so this fails as the refresh did, and says why in the console.
export const isLoggedIn = async (): Promise<boolean> => {
  if (accessToken === null) {
    try {
      await refreshLogin()
    } catch (error) {
      console.error('Error restoring the login:', error)
      throw error
    }
  }
  return accessToken !== null
}

// For useSyncExternalStore: whether the login has ended on its own, and a way to hear when that changes.
export const hasLoginEnded = (): boolean => loginEnded

export const subscribe = (listener: () => void) => {
  listeners.add(listener)
  return () => listeners.delete(listener)
}
