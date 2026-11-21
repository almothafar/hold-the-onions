import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MantineProvider } from '@mantine/core'
import { MemoryRouter, Route, Routes } from 'react-router'
import { describe, expect, it, vi } from 'vitest'
import { fetchJoke } from 'src/services/apiService'
import { isLoggedIn } from 'src/services/authService'
import Login from 'src/views/login/Login'

// The gateway is the boundary; the joke is third-party text from Spoonacular. Login is still a mock that accepts anyone.
vi.mock('src/services/apiService', () => ({
  fetchJoke: vi.fn(async () => 'A joke'),
  login: vi.fn(async (username, password) => ({
    data: { username, password, token: 'this-is-mock' },
  })),
}))

const renderLoginPage = () =>
  render(
    <MantineProvider env="test">
      <MemoryRouter initialEntries={['/login']}>
        <Routes>
          <Route path="/login" element={<Login />} />
          <Route path="/recipes" element={<p>The recipe list</p>} />
        </Routes>
      </MemoryRouter>
    </MantineProvider>,
  )

const usernameField = () => screen.getByPlaceholderText('Username')
const passwordField = () => screen.getByPlaceholderText('Password')
const loginButton = () => screen.getByRole('button', { name: 'Login' })

describe('Login', () => {
  it('shows markup in the joke as text instead of running it', async () => {
    const joke = 'Why did the <img src="x" onerror="alert(1)"> cross the road?'
    fetchJoke.mockResolvedValue(joke)

    renderLoginPage()

    expect(await screen.findByText(joke)).toBeInTheDocument()
  })

  it('shows each line of the joke as its own paragraph', async () => {
    fetchJoke.mockResolvedValue('What do you call a fake noodle?\nAn impasta.')

    renderLoginPage()

    const firstLine = await screen.findByText('What do you call a fake noodle?')
    expect(firstLine.tagName).toBe('P')
    expect(screen.getByText('An impasta.').tagName).toBe('P')
  })

  it('keeps Login disabled until the username and the password have six characters each', async () => {
    const user = userEvent.setup()
    renderLoginPage()

    await user.type(usernameField(), 'tester')
    await user.type(passwordField(), 'short')
    expect(loginButton()).toBeDisabled()

    await user.type(passwordField(), '1')
    expect(loginButton()).toBeEnabled()

    await user.clear(usernameField())
    await user.type(usernameField(), 'teste')
    expect(loginButton()).toBeDisabled()
  })

  // Whether each submit event was cancelled, as seen once React has handled it: a submit nobody cancels makes the
  // browser send the form, and that reloads the page.
  const watchSubmits = () => {
    const cancelled = []
    const record = (event) => cancelled.push(event.defaultPrevented)
    document.addEventListener('submit', record)
    return { cancelled, stop: () => document.removeEventListener('submit', record) }
  }

  it.each([
    ['clicking Login', (user) => user.click(loginButton())],
    ['pressing Enter in the password field', (user) => user.type(passwordField(), '{Enter}')],
  ])('logs you in by %s without the browser also sending the form', async (_, submit) => {
    const user = userEvent.setup()
    renderLoginPage()
    await user.type(usernameField(), 'tester')
    await user.type(passwordField(), 'secret1')
    const submits = watchSubmits()

    await submit(user)

    expect(await screen.findByText('The recipe list')).toBeInTheDocument()
    submits.stop()
    expect(submits.cancelled).toEqual([true])
  })

  it('logs you in and opens the recipe list', async () => {
    const user = userEvent.setup()
    renderLoginPage()

    await user.type(usernameField(), 'tester')
    await user.type(passwordField(), 'secret1')
    await user.click(loginButton())

    expect(await screen.findByText('The recipe list')).toBeInTheDocument()
    expect(await isLoggedIn()).toBe(true)
  })

  it('explains a username that is too short once you leave the field', async () => {
    const user = userEvent.setup()
    renderLoginPage()

    await user.type(usernameField(), 'abc')
    expect(usernameField()).not.toBeInvalid()

    await user.tab()
    expect(usernameField()).toBeInvalid()
    expect(usernameField()).toHaveAccessibleDescription(/at least 6 characters long/)

    await user.type(usernameField(), 'def')
    expect(usernameField()).not.toBeInvalid()
  })
})
