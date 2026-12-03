import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes, useNavigate } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { connectLogin, refresh } from 'src/services/apiService'
import { userLogin, userLogout } from 'src/services/authService'
import { failedWith } from 'src/test/failedWith'
import RequireAuth from 'src/components/RequireAuth'

// The gateway is the boundary. There is no refresh cookie unless a test says so, and logging in answers an access token.
vi.mock('src/services/apiService', () => ({
  connectLogin: vi.fn(),
  login: vi.fn(async () => ({ accessToken: 'token-from-login', expiresIn: 900 })),
  logout: vi.fn(async () => {}),
  refresh: vi.fn(async () => {
    throw failedWith(401)
  }),
}))

// What authService handed apiService when it loaded: a refresh after a 401. Taken now, because mockReset forgets the
// call before each test.
const apiServiceAsks = connectLogin.mock.lastCall[0]

const BackButton = () => {
  const navigate = useNavigate()
  return (
    <button type="button" onClick={() => navigate(-1)}>
      Back
    </button>
  )
}

// The recipes, opened from another page; the login page has the browser's Back button.
const renderRecipes = () =>
  render(
    <MemoryRouter initialEntries={['/elsewhere', '/recipes']} initialIndex={1}>
      <Routes>
        <Route path="/elsewhere" element={<p>Another page</p>} />
        <Route
          path="/recipes"
          element={
            <RequireAuth>
              <p>The recipes</p>
            </RequireAuth>
          }
        />
        <Route
          path="/login"
          element={
            <>
              <p>The login page</p>
              <BackButton />
            </>
          }
        />
      </Routes>
    </MemoryRouter>,
  )

describe('RequireAuth', () => {
  afterEach(async () => {
    await userLogout()
  })

  it('shows the page once logged in', async () => {
    await userLogin('tester', 'secret1')

    renderRecipes()

    expect(await screen.findByText('The recipes')).toBeInTheDocument()
  })

  it('restores the login with the refresh cookie after a reload', async () => {
    refresh.mockResolvedValueOnce({ accessToken: 'token-from-refresh', expiresIn: 900 })

    renderRecipes()

    expect(await screen.findByText('The recipes')).toBeInTheDocument()
  })

  // In place of the page: going back to it would only send you to the login page again.
  it('sends you to the login page when logged out, and Back leaves the app’s pages', async () => {
    renderRecipes()
    await screen.findByText('The login page')

    await userEvent.click(screen.getByRole('button', { name: 'Back' }))

    expect(await screen.findByText('Another page')).toBeInTheDocument()
  })

  it('sends you to the login page when your login ends while the page is open', async () => {
    await userLogin('tester', 'secret1')
    renderRecipes()
    await screen.findByText('The recipes')

    await apiServiceAsks.renew()

    expect(await screen.findByText('The login page')).toBeInTheDocument()
  })
})
