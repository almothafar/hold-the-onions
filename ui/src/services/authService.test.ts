import { afterEach, describe, expect, it, vi, type Mock } from 'vitest'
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
const apiServiceAsks = vi.mocked(connectLogin).mock.lastCall![0]

// Has the gateway hold its next answer to the call until the test releases it.
const held = (call: Mock<() => Promise<void>>) => {
  let release = () => {}
  call.mockImplementationOnce(() => new Promise((resolve) => (release = resolve)))
  return () => release()
}

// The gateway's answer to a call, for the test to give when it likes.
interface HeldAnswer {
  resolve: (answer: unknown) => void
  reject: (failure: unknown) => void
}

// Everything the browser keeps between visits, as one string.
const storedValues = () =>
  Array.from({ length: localStorage.length }, (_, index) =>
    localStorage.getItem(localStorage.key(index)!),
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
    vi.mocked(login).mockRejectedValueOnce(failedWith(401))
    vi.mocked(refresh).mockRejectedValue(failedWith(401))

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
    vi.mocked(refresh).mockRejectedValueOnce(failedWith(401))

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
    vi.mocked(refresh).mockRejectedValue(failedWith(401))

    expect(await apiServiceAsks.renew()).toBe(false)

    expect(hasLoginEnded()).toBe(true)
    expect(heard).toHaveBeenCalled()
    expect(apiServiceAsks.accessToken()).toBeNull()
    expect(await isLoggedIn()).toBe(false)
    stopListening()
  })

  it('starts afresh when you log in again after the login ended', async () => {
    vi.mocked(refresh).mockRejectedValueOnce(failedWith(401))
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
  it.each<[string, (answer: HeldAnswer) => void]>([
    [
      'swaps the cookie',
      (answer) => answer.resolve({ accessToken: 'token-from-refresh', expiresIn: 900 }),
    ],
    ['refuses it', (answer) => answer.reject(failedWith(401))],
  ])(
    'stays logged out when you log out during a refresh and the gateway then %s',
    async (_, answerWith) => {
      await userLogin('tester', 'secret1')
      const answer = {} as HeldAnswer
      vi.mocked(refresh).mockImplementationOnce(
        () =>
          new Promise((resolve, reject) => {
            Object.assign(answer, { resolve, reject })
          }),
      )
      const renewing = apiServiceAsks.renew()
      await vi.waitFor(() => expect(refresh).toHaveBeenCalled())

      const loggingOut = userLogout()
      answerWith(answer)
      await loggingOut

      expect(await renewing).toBe(false)
      expect(apiServiceAsks.accessToken()).toBeNull()
      expect(hasLoginEnded()).toBe(false)
    },
  )

  // A call that was sent before the logout, and refused, would otherwise refresh the login the logout is ending.
  it('asks for no refresh while a logout is on its way', async () => {
    await userLogin('tester', 'secret1')
    const logoutAnswered = held(vi.mocked(logout))

    const loggingOut = userLogout()

    expect(await apiServiceAsks.renew()).toBe(false)
    expect(await isLoggedIn()).toBe(false)
    expect(refresh).not.toHaveBeenCalled()
    expect(hasLoginEnded()).toBe(false)
    logoutAnswered()
    await loggingOut
  })

  // Answered after the login, the logout's Set-Cookie would clear the new login's cookie.
  it('logs in only once the logout before it has been answered', async () => {
    await userLogin('tester', 'secret1')
    const logoutAnswered = held(vi.mocked(logout))
    userLogout()

    const loggingIn = userLogin('tester', 'secret1')
    await Promise.resolve()

    expect(login).toHaveBeenCalledOnce()
    logoutAnswered()
    await loggingIn
    expect(login).toHaveBeenCalledTimes(2)
    expect(await isLoggedIn()).toBe(true)
  })

  // A timeout, a 502 or a 429 says nothing about the login, so the caller says what went wrong and the login stays.
  it.each([
    [
      'times out',
      Object.assign(new Error('timeout of 10000ms exceeded'), { code: 'ECONNABORTED' }),
    ],
    ['answers 502', failedWith(502)],
    ['answers 429', failedWith(429, { 'retry-after': '30' })],
  ])('keeps the login when the refresh %s', async (_, failure) => {
    await userLogin('tester', 'secret1')
    vi.mocked(refresh).mockRejectedValueOnce(failure)

    await expect(apiServiceAsks.renew()).rejects.toBe(failure)

    expect(hasLoginEnded()).toBe(false)
    expect(apiServiceAsks.accessToken()).toBe('token-from-login')
  })

  // Only the gateway's refusal tells that the login is over; the page says what went wrong otherwise.
  it.each([
    ['answers 502', failedWith(502)],
    ['answers 429', failedWith(429, { 'retry-after': '3' })],
  ])(
    'fails, and says why in the console, when the refresh after a reload %s',
    async (_, failure) => {
      const consoleError = vi.spyOn(console, 'error').mockImplementation(() => {})
      vi.mocked(refresh).mockRejectedValueOnce(failure)

      await expect(isLoggedIn()).rejects.toBe(failure)

      expect(hasLoginEnded()).toBe(false)
      expect(consoleError).toHaveBeenCalled()
    },
  )

  // Such as a page that a proxy answered in the gateway's place.
  it.each([
    ['nothing', null],
    ['a page', '<html>Please sign in to the Wi-Fi</html>'],
  ])('takes no login from a refresh that answers %s', async (_, answer) => {
    vi.spyOn(console, 'error').mockImplementation(() => {})
    vi.mocked(refresh).mockResolvedValue(answer)

    await expect(isLoggedIn()).rejects.toThrow('no access token')
    await userLogin('tester', 'secret1')
    await expect(apiServiceAsks.renew()).rejects.toThrow('no access token')
    expect(apiServiceAsks.accessToken()).toBe('token-from-login')
  })

  it('takes no login from a login that answers without an access token', async () => {
    vi.mocked(login).mockResolvedValueOnce('<html>Please sign in to the Wi-Fi</html>')
    vi.mocked(refresh).mockRejectedValue(failedWith(401))

    await expect(userLogin('tester', 'secret1')).rejects.toThrow('no access token')

    expect(await isLoggedIn()).toBe(false)
  })

  // The tabs share the refresh cookie: a tab that refreshed at the same time as another would send the cookie the other
  // just swapped, and the gateway would end the login.
  it('logs in, refreshes and logs out in turn with the app’s other tabs', async () => {
    const turns: { name: string; grant: () => void }[] = []
    Object.defineProperty(navigator, 'locks', {
      configurable: true,
      value: {
        request: (name: string, call: () => unknown) =>
          new Promise((resolve) => {
            turns.push({ name, grant: () => resolve(call()) })
          }),
      },
    })
    try {
      const restoring = isLoggedIn()
      await Promise.resolve()
      expect(refresh).not.toHaveBeenCalled()

      turns[0].grant()
      expect(await restoring).toBe(true)
      const loggingOut = userLogout()
      turns[1].grant()
      await loggingOut
      const loggingIn = userLogin('tester', 'secret1')
      turns[2].grant()
      await loggingIn

      expect(refresh).toHaveBeenCalledOnce()
      expect(logout).toHaveBeenCalledOnce()
      expect(login).toHaveBeenCalledOnce()
      expect(new Set(turns.map((turn) => turn.name)).size).toBe(1)
    } finally {
      Reflect.deleteProperty(navigator, 'locks')
    }
  })

  it('logs out here even when the gateway does not answer', async () => {
    const consoleError = vi.spyOn(console, 'error').mockImplementation(() => {})
    vi.mocked(logout).mockRejectedValueOnce(new Error('Network Error'))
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
