import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MantineProvider } from '@mantine/core'
import { MemoryRouter, Route, Routes } from 'react-router'
import { describe, expect, it, vi } from 'vitest'
import { logout } from 'src/services/apiService'
import { userLogin } from 'src/services/authService'
import AppHeader from 'src/components/AppHeader'

// The gateway is the boundary.
vi.mock('src/services/apiService', () => ({
  connectLogin: vi.fn(),
  login: vi.fn(async () => ({ accessToken: 'token-from-login', expiresIn: 900 })),
  logout: vi.fn(async () => {}),
  refresh: vi.fn(async () => ({ accessToken: 'token-from-refresh', expiresIn: 900 })),
}))

const renderHeader = () =>
  render(
    <MantineProvider env="test">
      <MemoryRouter initialEntries={['/recipes']}>
        <Routes>
          <Route path="/recipes" element={<AppHeader />} />
          <Route path="/login" element={<p>The login page</p>} />
        </Routes>
      </MemoryRouter>
    </MantineProvider>,
  )

describe('AppHeader', () => {
  // The gateway may be slow, or down: the logout doesn't wait for its answer.
  it('opens the login page as soon as you log out, before the gateway answers', async () => {
    const user = userEvent.setup()
    let answerLogout = () => {}
    vi.mocked(logout).mockImplementationOnce(
      () => new Promise((resolve) => (answerLogout = resolve)),
    )
    await userLogin('tester', 'secret1')
    renderHeader()

    await user.click(screen.getByRole('button', { name: 'Logout' }))
    await user.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Logout' }))

    expect(await screen.findByText('The login page')).toBeInTheDocument()
    expect(logout).toHaveBeenCalledOnce()
    answerLogout()
  })
})
