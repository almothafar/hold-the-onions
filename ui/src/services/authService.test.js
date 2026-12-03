import { afterEach, describe, expect, it, vi } from 'vitest'
import { connectLogin, login, logout, refresh } from 'src/services/apiService'
import {
  hasLoginEnded,
  isLoggedIn,
  subscribe,
  userLogin,
  userLogout,
} from 'src/services/authService'
import { failedWith } from 'src/test/failedWith'

// The gateway is the boundary. Its login and its refresh answer with an access token unless a test says otherwise, and the
// calls can be counted.
vi.mock('src/services/apiService', () => ({
  connectLogin: vi.fn(),
  login: vi.fn(async () => ({ accessToken: 'token-from-login', expiresIn: 900 })),
  logout: vi.fn(async () => {}),
  refresh: vi.fn(async () => ({ accessToken: 'token-from-refresh', expiresIn: 900 })),
}))

// What authService handed apiService when it loaded: how a call that needs a login gets the access token, and a new one
// after a 401. Taken now, because mockReset forgets the call before each test.
const apiServiceAsks = connectLogin.mock.lastCall[0]

// Everything the browser keeps between visits, as one string.
const storedValues = () =>
  Array.from({ length: localStorage.length }, (_, index) =>
    localStorage.getItem(localStorage.key(index)),
  ).join('\n')

describe('authService', () => {
  // The login lives in memory, which a reload would clear; logging out clears it between tests.
  afterEach(async () => {
    await userLogout()
  })

  it('keeps the access token in memory only, and no password', async () => {
    await userLogin('tester', 'secret1')

    expect(apiServiceAsks.accessToken()).toBe('token-from-login')
    expect(storedValues()).not.toContain('token-from-login')
    expect(storedValues()).not.toContain('secret1')
  })

  it('is logged in after logging in, without asking for a refresh', async () => {
    await userLogin('tester', 'secret1')

    expect(await isLoggedIn()).toBe(true)
    expect(refresh).not.toHaveBeenCalled()
  })

  it('asks the gateway once to log in', async () => {
    await userLogin('tester', 'secret1')

    expect(login).toHaveBeenCalledExactlyOnceWith('tester', 'secret1')
  })

  it('stays logged out when the gateway refuses the login', async () => {
    login.mockRejectedValueOnce(failedWith(401))
    refresh.mockRejectedValue(failedWith(401))

    await expect(userLogin('tester', 'wrong-password')).rejects.toMatchObject({
      response: { status: 401 },
    })

    expect(await isLoggedIn()).toBe(false)
  })

  // As after a reload: no access token in memory, but a refresh cookie the gateway swaps for one.
  it('restores the login with a refresh when no access token is in memory', async () => {
    expect(await isLoggedIn()).toBe(true)

    expect(refresh).toHaveBeenCalledOnce()
    expect(apiServiceAsks.accessToken()).toBe('token-from-refresh')
  })

  it('is logged out when the gateway refuses the refresh', async () => {
    refresh.mockRejectedValueOnce(failedWith(401))

    expect(await isLoggedIn()).toBe(false)
    expect(hasLoginEnded()).toBe(false)
  })

  // The gateway ends a login whose refresh cookie is used twice.
  it('asks for one refresh however many ask at once', async () => {
    await Promise.all([isLoggedIn(), isLoggedIn(), apiServiceAsks.renew()])

    expect(refresh).toHaveBeenCalledOnce()
  })

  it('gets a new access token for one the gateway refused', async () => {
    await userLogin('tester', 'secret1')

    expect(await apiServiceAsks.renew()).toBe(true)

    expect(apiServiceAsks.accessToken()).toBe('token-from-refresh')
    expect(hasLoginEnded()).toBe(false)
  })

  it('ends the login when the gateway refuses to renew the access token, and says so', async () => {
    const heard = vi.fn()
    const stopListening = subscribe(heard)
    await userLogin('tester', 'secret1')
    refresh.mockRejectedValue(failedWith(401))

    expect(await apiServiceAsks.renew()).toBe(false)

    expect(hasLoginEnded()).toBe(true)
    expect(heard).toHaveBeenCalled()
    expect(apiServiceAsks.accessToken()).toBeNull()
    expect(await isLoggedIn()).toBe(false)
    stopListening()
  })

  it('starts afresh when you log in again after the login ended', async () => {
    refresh.mockRejectedValueOnce(failedWith(401))
    await apiServiceAsks.renew()

    await userLogin('tester', 'secret1')

    expect(hasLoginEnded()).toBe(false)
    expect(await isLoggedIn()).toBe(true)
  })

  it('logs out at the gateway too', async () => {
    await userLogin('tester', 'secret1')

    await userLogout()

    expect(logout).toHaveBeenCalledOnce()
    expect(apiServiceAsks.accessToken()).toBeNull()
  })

  // A refresh still on its way when you log out; the gateway answers it only once you have.
  it.each([
    [
      'swaps the cookie',
      (answer) => answer.resolve({ accessToken: 'token-from-refresh', expiresIn: 900 }),
    ],
    ['refuses it', (answer) => answer.reject(failedWith(401))],
  ])(
    'stays logged out when you log out during a refresh and the gateway then %s',
    async (_, answerWith) => {
      await userLogin('tester', 'secret1')
      const answer = {}
      refresh.mockImplementationOnce(
        () =>
          new Promise((resolve, reject) => {
            Object.assign(answer, { resolve, reject })
          }),
      )
      const renewing = apiServiceAsks.renew()

      await userLogout()
      answerWith(answer)

      expect(await renewing).toBe(false)
      expect(apiServiceAsks.accessToken()).toBeNull()
      expect(hasLoginEnded()).toBe(false)
    },
  )

  it('logs out here even when the gateway does not answer', async () => {
    const consoleError = vi.spyOn(console, 'error').mockImplementation(() => {})
    logout.mockRejectedValueOnce(new Error('Network Error'))
    await userLogin('tester', 'secret1')

    await userLogout()

    expect(apiServiceAsks.accessToken()).toBeNull()
    expect(consoleError).toHaveBeenCalled()
  })

  it.each([
    ['the password that the first versions kept', 'user', JSON.stringify({ password: 'secret1' })],
    ['the access token that the last version kept', 'token', 'token-from-gateway'],
  ])('clears %s in the browser when the app loads', async (_, key, value) => {
    localStorage.setItem(key, value)
    vi.resetModules()

    await import('src/services/authService')

    expect(localStorage.getItem(key)).toBeNull()
  })
})
