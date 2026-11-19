import { describe, expect, it, vi } from 'vitest'
import { login } from 'src/services/apiService'
import { isLoggedIn, userLogin, userLogout } from 'src/services/authService'

// The gateway is the boundary. Its login answers like today's mock one, password echoed back, and the calls can be counted.
// Not wrapped with importOriginal: through the apiService ↔ authService import cycle, authService would get the unwrapped login.
vi.mock('src/services/apiService', () => ({
  login: vi.fn(async (username, password) => ({
    data: { username, password, token: 'this-is-mock' },
  })),
}))

// Everything the browser keeps between visits, as one string.
const storedValues = () =>
  Array.from({ length: localStorage.length }, (_, index) =>
    localStorage.getItem(localStorage.key(index)),
  ).join('\n')

// The header these functions build is tested in apiService.test.js, on the request itself.
describe('authService', () => {
  it('is logged out before anyone logs in', async () => {
    expect(await isLoggedIn()).toBe(false)
  })

  it('is logged in after logging in', async () => {
    await userLogin('tester', 'secret1')

    expect(await isLoggedIn()).toBe(true)
  })

  it('is logged out again after logging out', async () => {
    await userLogin('tester', 'secret1')
    await userLogout()

    expect(await isLoggedIn()).toBe(false)
  })

  it('keeps no password in the browser after logging in', async () => {
    await userLogin('tester', 'secret1')

    expect(storedValues()).not.toContain('secret1')
  })

  it('asks the gateway once to log in', async () => {
    await userLogin('tester', 'secret1')

    expect(login).toHaveBeenCalledExactlyOnceWith('tester', 'secret1')
  })

  it('clears the password that earlier versions kept in the browser', async () => {
    const earlierEntry = { username: 'tester', password: 'secret1', token: 'this-is-mock' }
    localStorage.setItem('user', JSON.stringify(earlierEntry))
    vi.resetModules()

    await import('src/services/authService')

    expect(storedValues()).not.toContain('secret1')
  })
})
