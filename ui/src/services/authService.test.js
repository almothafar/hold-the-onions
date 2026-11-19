import { describe, expect, it } from 'vitest'
import { isLoggedIn, userLogin, userLogout } from 'src/services/authService'

// What the session must keep doing through the auth fixes. The header these functions build is #14's to test.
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
