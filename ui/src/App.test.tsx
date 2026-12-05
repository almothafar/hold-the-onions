import { act, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MantineProvider } from '@mantine/core'
import { afterEach, describe, expect, it, vi } from 'vitest'
import App from 'src/App'
import { connectLogin, logout, refresh } from 'src/services/apiService'
import { isLoggedIn, userLogout } from 'src/services/authService'
import { failedWith } from 'src/test/failedWith'

// The gateway is the boundary. The login page asks it for trivia as soon as it shows. Once you log out, it refuses every
// refresh, as it does once it has cleared the refresh cookie.
vi.mock('src/services/apiService', () => {
  const refresh = vi.fn()
  const cookieCleared = Object.assign(new Error('Request failed with status code 401'), {
    response: { status: 401 },
  })
  return {
    connectLogin: vi.fn(),
    fetchJoke: vi.fn(async () => 'A joke'),
    fetchTrivia: vi.fn(async () => 'A food fact'),
    login: vi.fn(),
    logout: vi.fn(async () => {
      refresh.mockRejectedValue(cookieCleared)
    }),
    refresh,
    searchRecipe: vi.fn(),
  }
})

// What authService handed apiService when it loaded; a call that needs a login asks for a new token through it after a
// 401. Taken now, because mockReset forgets the call before each test.
const apiServiceAsks = vi.mocked(connectLogin).mock.lastCall![0]

const html = document.documentElement

// The whole app opened at the given path, as after a reload: the access token is gone, and the refresh cookie holds a
// login unless the test says otherwise, or the refresh fails as the test says. env="test" turns off Mantine's
// transitions and portals.
const openApp = (
  path: string,
  { loggedIn = true, refreshFailure }: { loggedIn?: boolean; refreshFailure?: Error } = {},
) => {
  if (refreshFailure) {
    vi.mocked(refresh).mockRejectedValue(refreshFailure)
  } else if (loggedIn) {
    vi.mocked(refresh).mockResolvedValue({ accessToken: 'token-from-gateway', expiresIn: 900 })
  } else {
    vi.mocked(refresh).mockRejectedValue(failedWith(401))
  }
  window.history.pushState({}, '', path)
  render(
    <MantineProvider env="test">
      <App />
    </MantineProvider>,
  )
}

// The layout, the pages and the search page are lazy: on a cold run, loading them can take longer than findBy's default
// second.
const lazyPage = { timeout: 5000 }

const renderAppAt = async (path: string) => {
  openApp(path)
  await screen.findByText('Recipe Search', {}, lazyPage)
}

const showsNotFound = async () => {
  expect(await screen.findByText("Oops! You're lost.", {}, lazyPage)).toBeInTheDocument()
  expect(window.location.pathname).toBe('/404')
}

const showsLogin = async () => {
  expect(await screen.findByRole('heading', { name: 'Login' }, lazyPage)).toBeInTheDocument()
  expect(window.location.pathname).toBe('/login')
}

// The login lives in memory, which a reload clears; logging out clears it between tests.
afterEach(async () => {
  await userLogout()
})

describe('a path that matches no page', () => {
  it.each(['/nope', '/recipes/nope'])('shows the 404 page at %s once logged in', async (path) => {
    openApp(path)

    await showsNotFound()
  })

  // Until the login check answers, everyone looks logged out. A redirect made before then goes to the login page, and
  // lands there for good if the check is slow.
  it('goes to the 404 page without passing through the login page', async () => {
    const replaced = vi.spyOn(window.history, 'replaceState')
    openApp('/nope')

    await showsNotFound()

    expect(replaced.mock.calls.map(([, , url]) => url)).not.toContain('/login')
  })

  it.each(['/nope', '/recipes/nope'])(
    'shows the login page at %s before logging in',
    async (path) => {
      openApp(path, { loggedIn: false })

      await showsLogin()
    },
  )

  it('shows the login page when the login cannot be checked', async () => {
    vi.spyOn(console, 'error').mockImplementation(() => {})
    openApp('/nope', { refreshFailure: failedWith(502) })

    await showsLogin()
  })
})

describe('the root path', () => {
  it('shows the recipe search once logged in', async () => {
    openApp('/')

    expect(await screen.findByText('Recipe Search', {}, lazyPage)).toBeInTheDocument()
    expect(window.location.pathname).toBe('/recipes/list')
  })

  it('shows the login page before logging in', async () => {
    openApp('/', { loggedIn: false })

    await showsLogin()
  })
})

describe('the app shell', () => {
  it('shows the logo in the navbar, linking to the recipe list', async () => {
    await renderAppAt('/recipes/list')

    const navbar = screen.getByRole('navigation', { name: 'Main' })
    const logo = within(navbar).getByRole('link', { name: 'YUM Controller' })

    expect(logo).toHaveAttribute('href', '/recipes')
  })

  it('switches to the colour scheme chosen in the header', async () => {
    const user = userEvent.setup()
    await renderAppAt('/recipes/list')
    expect(html).toHaveAttribute('data-mantine-color-scheme', 'light')

    await user.click(screen.getByRole('button', { name: 'Colour scheme' }))
    await user.click(screen.getByRole('menuitem', { name: 'Dark' }))

    expect(html).toHaveAttribute('data-mantine-color-scheme', 'dark')
  })

  it('keeps you logged in when you cancel the logout', async () => {
    const user = userEvent.setup()
    await renderAppAt('/recipes/list')

    await user.click(screen.getByRole('button', { name: 'Logout' }))
    const dialog = screen.getByRole('dialog', { name: 'Confirmation' })
    await user.click(within(dialog).getByRole('button', { name: 'Cancel' }))

    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(screen.getByText('Recipe Search')).toBeInTheDocument()
    expect(await isLoggedIn()).toBe(true)
  })

  it('logs you out and shows the login page when you confirm the logout', async () => {
    const user = userEvent.setup()
    await renderAppAt('/recipes/list')

    await user.click(screen.getByRole('button', { name: 'Logout' }))
    const dialog = screen.getByRole('dialog', { name: 'Confirmation' })
    await user.click(within(dialog).getByRole('button', { name: 'Logout' }))

    expect(await screen.findByRole('heading', { name: 'Login' })).toBeInTheDocument()
    expect(logout).toHaveBeenCalledOnce()
    expect(await isLoggedIn()).toBe(false)
  })
})

describe('a login', () => {
  it('goes on after a reload, through the refresh cookie', async () => {
    await renderAppAt('/recipes/list')

    expect(refresh).toHaveBeenCalledOnce()
  })

  // Each reload refreshes, and the gateway limits refreshes per client. The login is still there, so the page stays,
  // and says when a reload works again.
  it('stays, and says when to reload, when the gateway refuses too many refreshes', async () => {
    vi.spyOn(console, 'error').mockImplementation(() => {})
    openApp('/recipes/list', { refreshFailure: failedWith(429, { 'retry-after': '3' }) })

    expect(await screen.findByRole('alert', {}, lazyPage)).toHaveTextContent(
      'Too many reloads for now. Reloading works again in 3 seconds.',
    )
    expect(window.location.pathname).toBe('/recipes/list')
  })

  // As when a search gets a 401 and the gateway then refuses to refresh: apiService asks for a new token, and none comes.
  it('goes back to the login page, which says so, when it ends while a page is open', async () => {
    await renderAppAt('/recipes/list')
    vi.mocked(refresh).mockRejectedValue(failedWith(401))

    await act(() => apiServiceAsks.renew())

    await showsLogin()
    expect(screen.getByRole('alert')).toHaveTextContent(
      'Your login has ended. Please log in again.',
    )
  })
})
