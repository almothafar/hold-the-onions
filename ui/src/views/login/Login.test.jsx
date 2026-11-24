import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MantineProvider } from '@mantine/core'
import { MemoryRouter, Route, Routes } from 'react-router'
import { describe, expect, it, vi } from 'vitest'
import { fetchJoke, fetchTrivia } from 'src/services/apiService'
import { isLoggedIn } from 'src/services/authService'
import Login from 'src/views/login/Login'

// The gateway is the boundary; the trivia and the joke are third-party text from Spoonacular. Login is still a mock
// that accepts anyone.
vi.mock('src/services/apiService', () => ({
  fetchJoke: vi.fn(async () => 'A joke'),
  fetchTrivia: vi.fn(async () => 'A food fact'),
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
const jokeButton = () => screen.getByRole('button', { name: 'Tell me a joke (adult humour)' })
const backButton = () => screen.getByRole('button', { name: 'Back to the trivia' })

describe('Login', () => {
  it('shows trivia and asks for no joke when it opens', async () => {
    fetchTrivia.mockResolvedValue('Honey never spoils.')

    renderLoginPage()

    expect(await screen.findByText('Honey never spoils.')).toBeInTheDocument()
    expect(fetchJoke).not.toHaveBeenCalled()
  })

  it('shows a joke in place of the trivia when you ask, and the same trivia again when you go back', async () => {
    const user = userEvent.setup()
    const joke = 'What do you call a fake noodle? An impasta.'
    fetchTrivia.mockResolvedValue('Honey never spoils.')
    fetchJoke.mockResolvedValue(joke)
    renderLoginPage()
    await screen.findByText('Honey never spoils.')

    await user.click(jokeButton())
    expect(await screen.findByText(joke)).toBeInTheDocument()
    expect(screen.queryByText('Honey never spoils.')).not.toBeInTheDocument()

    await user.click(backButton())
    expect(screen.getByText('Honey never spoils.')).toBeInTheDocument()
    expect(screen.queryByText(joke)).not.toBeInTheDocument()
    expect(fetchTrivia).toHaveBeenCalledTimes(1)
    expect(fetchJoke).toHaveBeenCalledTimes(1)
  })

  it('keeps focus on the button as it switches between the trivia and a joke', async () => {
    const user = userEvent.setup()
    renderLoginPage()

    await user.click(jokeButton())
    expect(await screen.findByText('A joke')).toBeInTheDocument()
    expect(backButton()).toHaveFocus()

    await user.keyboard('{Enter}')
    expect(jokeButton()).toHaveFocus()
  })

  it('asks for one joke however often you click while it is on its way', async () => {
    const user = userEvent.setup()
    let answer
    fetchJoke.mockReturnValue(new Promise((resolve) => (answer = resolve)))
    renderLoginPage()

    await user.click(jokeButton())
    await user.click(jokeButton())
    answer('A joke')

    expect(await screen.findByText('A joke')).toBeInTheDocument()
    expect(fetchJoke).toHaveBeenCalledTimes(1)
  })

  it('stays on the trivia when the joke cannot be had', async () => {
    const user = userEvent.setup()
    const consoleError = vi.spyOn(console, 'error').mockImplementation(() => {})
    fetchTrivia.mockResolvedValue('Honey never spoils.')
    fetchJoke.mockRejectedValue(new Error('Request failed with status code 503'))
    renderLoginPage()
    await screen.findByText('Honey never spoils.')

    await user.click(jokeButton())

    await waitFor(() => expect(consoleError).toHaveBeenCalled())
    expect(screen.getByText('Honey never spoils.')).toBeInTheDocument()
    expect(jokeButton()).toBeInTheDocument()
  })

  it.each([
    ['the trivia', () => fetchTrivia, async () => {}],
    ['a joke', () => fetchJoke, (user) => user.click(jokeButton())],
  ])('shows markup in %s as text instead of running it', async (_, service, show) => {
    const user = userEvent.setup()
    const text = 'Why did the <img src="x" onerror="alert(1)"> cross the road?'
    service().mockResolvedValue(text)
    renderLoginPage()

    await show(user)

    expect(await screen.findByText(text)).toBeInTheDocument()
  })

  it('shows each line of the trivia as its own paragraph', async () => {
    fetchTrivia.mockResolvedValue('Honey never spoils.\nJars from ancient tombs were still edible.')

    renderLoginPage()

    const firstLine = await screen.findByText('Honey never spoils.')
    expect(firstLine.tagName).toBe('P')
    expect(screen.getByText('Jars from ancient tombs were still edible.').tagName).toBe('P')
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
