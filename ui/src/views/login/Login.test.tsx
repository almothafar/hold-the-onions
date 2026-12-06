import { render, screen, waitFor } from '@testing-library/react'
import userEvent, { type UserEvent } from '@testing-library/user-event'
import { MantineProvider } from '@mantine/core'
import { MemoryRouter, Route, Routes, type InitialEntry } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { connectLogin, fetchJoke, fetchTrivia, login } from 'src/services/apiService'
import { isLoggedIn, userLogout } from 'src/services/authService'
import { failedWith } from 'src/test/failedWith'
import Login from 'src/views/login/Login'

// The gateway is the boundary; the trivia and the joke are third-party text from Spoonacular. Logging in answers an
// access token unless a test says otherwise, and there is no refresh cookie for a refresh to swap.
vi.mock('src/services/apiService', () => ({
  connectLogin: vi.fn(),
  fetchJoke: vi.fn(async () => 'A joke'),
  fetchTrivia: vi.fn(async () => 'A food fact'),
  login: vi.fn(async () => ({ accessToken: 'token-from-gateway', expiresIn: 900 })),
  logout: vi.fn(async () => {}),
  refresh: vi.fn(async () => {
    throw failedWith(401)
  }),
}))

// What authService handed apiService when it loaded: a refresh after a 401, which the gateway refuses here, so that the
// login ends. Taken now, because mockReset forgets the call before each test.
const apiServiceAsks = vi.mocked(connectLogin).mock.lastCall![0]

// At /login, or at the entry a page sent you to it with.
const renderLoginPage = (entry: InitialEntry = '/login') =>
  render(
    <MantineProvider env="test">
      <MemoryRouter initialEntries={[entry]}>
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
const jokeButton = () => screen.getByRole('button', { name: 'Tell me a joke' })
const backButton = () => screen.getByRole('button', { name: 'Back to the trivia' })

describe('Login', () => {
  // The login lives in memory, which a reload clears; logging out clears it between tests.
  afterEach(async () => {
    await userLogout()
  })

  // A page sends you here when the gateway refuses to refresh your login.
  it('says your login has ended when the gateway refused to refresh it', async () => {
    await apiServiceAsks.renew()

    renderLoginPage()

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Your login has ended. Please log in again.',
    )
  })

  // A reload keeps the state of the page's address, here from an earlier version that said so there, but starts the
  // login afresh.
  it('says nothing has ended once the page reloads', async () => {
    renderLoginPage({ pathname: '/login', state: { loginEnded: true } })

    await screen.findByText('A food fact')
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('says nothing has ended when you open it yourself', async () => {
    renderLoginPage()

    await screen.findByText('A food fact')
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('says why a new login failed, in place of the login that ended', async () => {
    const user = userEvent.setup()
    vi.mocked(login).mockRejectedValueOnce(failedWith(401))
    await apiServiceAsks.renew()
    renderLoginPage()

    await fillInAndLogIn(user)

    await waitFor(() =>
      expect(screen.getByRole('alert')).toHaveTextContent('Wrong username or password.'),
    )
    expect(screen.getAllByRole('alert')).toHaveLength(1)
  })

  it('links back to Spoonacular, where its trivia and jokes come from', async () => {
    renderLoginPage()

    expect(await screen.findByRole('link', { name: 'Spoonacular' })).toHaveAttribute(
      'href',
      'https://spoonacular.com/food-api',
    )
  })

  it('shows trivia and asks for no joke when it opens', async () => {
    vi.mocked(fetchTrivia).mockResolvedValue('Honey never spoils.')

    renderLoginPage()

    expect(await screen.findByText('Honey never spoils.')).toBeInTheDocument()
    expect(fetchJoke).not.toHaveBeenCalled()
  })

  it('shows a joke in place of the trivia when you ask, and the same trivia again when you go back', async () => {
    const user = userEvent.setup()
    const joke = 'What do you call a fake noodle? An impasta.'
    vi.mocked(fetchTrivia).mockResolvedValue('Honey never spoils.')
    vi.mocked(fetchJoke).mockResolvedValue(joke)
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
    let answer: (joke: string) => void = () => {}
    vi.mocked(fetchJoke).mockReturnValue(new Promise((resolve) => (answer = resolve)))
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
    vi.mocked(fetchTrivia).mockResolvedValue('Honey never spoils.')
    vi.mocked(fetchJoke).mockRejectedValue(new Error('Request failed with status code 503'))
    renderLoginPage()
    await screen.findByText('Honey never spoils.')

    await user.click(jokeButton())

    await waitFor(() => expect(consoleError).toHaveBeenCalled())
    expect(screen.getByText('Honey never spoils.')).toBeInTheDocument()
    expect(jokeButton()).toBeInTheDocument()
  })

  it.each<
    [string, () => typeof fetchTrivia | typeof fetchJoke, (user: UserEvent) => Promise<void>]
  >([
    ['the trivia', () => fetchTrivia, async () => {}],
    ['a joke', () => fetchJoke, (user) => user.click(jokeButton())],
  ])('shows markup in %s as text instead of running it', async (_, service, show) => {
    const user = userEvent.setup()
    const text = 'Why did the <img src="x" onerror="alert(1)"> cross the road?'
    vi.mocked(service()).mockResolvedValue(text)
    renderLoginPage()

    await show(user)

    expect(await screen.findByText(text)).toBeInTheDocument()
  })

  it('shows each line of the trivia as its own paragraph', async () => {
    vi.mocked(fetchTrivia).mockResolvedValue(
      'Honey never spoils.\nJars from ancient tombs were still edible.',
    )

    renderLoginPage()

    const firstLine = await screen.findByText('Honey never spoils.')
    expect(firstLine.tagName).toBe('P')
    expect(screen.getByText('Jars from ancient tombs were still edible.').tagName).toBe('P')
  })

  it('keeps Login disabled until a username and a password are filled in', async () => {
    const user = userEvent.setup()
    renderLoginPage()
    expect(loginButton()).toBeDisabled()

    await user.type(usernameField(), '   ')
    await user.type(passwordField(), 'p')
    expect(loginButton()).toBeDisabled()

    await user.type(usernameField(), 'a')
    expect(loginButton()).toBeEnabled()

    await user.clear(passwordField())
    expect(loginButton()).toBeDisabled()
  })

  const fillInAndLogIn = async (user: UserEvent) => {
    await user.type(usernameField(), 'tester')
    await user.type(passwordField(), 'secret1')
    await user.click(loginButton())
  }

  // Whether each submit event was cancelled, as seen once React has handled it: a submit nobody cancels makes the
  // browser send the form, and that reloads the page.
  const watchSubmits = () => {
    const cancelled: boolean[] = []
    const record = (event: Event) => cancelled.push(event.defaultPrevented)
    document.addEventListener('submit', record)
    return { cancelled, stop: () => document.removeEventListener('submit', record) }
  }

  it.each<[string, (user: UserEvent) => Promise<void>]>([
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

  it('logs you in with what you typed and opens the recipe list', async () => {
    const user = userEvent.setup()
    renderLoginPage()

    await fillInAndLogIn(user)

    expect(await screen.findByText('The recipe list')).toBeInTheDocument()
    expect(login).toHaveBeenCalledExactlyOnceWith('tester', 'secret1')
    expect(await isLoggedIn()).toBe(true)
  })

  it('says the username or password is wrong when the gateway refuses them, and stays', async () => {
    const user = userEvent.setup()
    const consoleError = vi.spyOn(console, 'error')
    vi.mocked(login).mockRejectedValueOnce(failedWith(401))
    renderLoginPage()

    await fillInAndLogIn(user)

    expect(await screen.findByRole('alert')).toHaveTextContent('Wrong username or password.')
    expect(consoleError).not.toHaveBeenCalled()
    expect(screen.queryByText('The recipe list')).not.toBeInTheDocument()
    expect(await isLoggedIn()).toBe(false)
    expect(loginButton()).toBeEnabled()
  })

  // The gateway's limit on login attempts per client says in Retry-After how long to wait.
  it('says when logging in works again once the gateway refuses too many attempts, and stays', async () => {
    const user = userEvent.setup()
    const consoleError = vi.spyOn(console, 'error')
    vi.mocked(login).mockRejectedValueOnce(failedWith(429, { 'retry-after': '12' }))
    renderLoginPage()

    await fillInAndLogIn(user)

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Too many login attempts for now. Logging in works again in 12 seconds.',
    )
    expect(consoleError).not.toHaveBeenCalled()
    expect(await isLoggedIn()).toBe(false)
    expect(loginButton()).toBeEnabled()
  })

  it.each([
    ['the gateway fails', () => failedWith(502)],
    ['no answer comes', () => new Error('Network Error')],
  ])('asks to try again when %s', async (_, failure) => {
    const user = userEvent.setup()
    const consoleError = vi.spyOn(console, 'error').mockImplementation(() => {})
    vi.mocked(login).mockRejectedValueOnce(failure())
    renderLoginPage()

    await fillInAndLogIn(user)

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'You could not be logged in. Please try again.',
    )
    expect(consoleError).toHaveBeenCalled()
    expect(await isLoggedIn()).toBe(false)
  })

  it('takes the failure away when you log in again', async () => {
    const user = userEvent.setup()
    let answer: (login: unknown) => void = () => {}
    vi.mocked(login).mockRejectedValueOnce(failedWith(401))
    vi.mocked(login).mockReturnValueOnce(new Promise((resolve) => (answer = resolve)))
    renderLoginPage()
    await fillInAndLogIn(user)
    await screen.findByRole('alert')

    await user.click(loginButton())

    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    answer({ accessToken: 'token-from-gateway', expiresIn: 900 })
    expect(await screen.findByText('The recipe list')).toBeInTheDocument()
  })
})
