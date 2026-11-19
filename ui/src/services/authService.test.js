import { describe, expect, it } from 'vitest'
import { isLoggedIn, userLogin, userLogout } from 'src/services/authService'

// What the mock login must keep doing through its fix in #14, which tests the header these functions build.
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
})
