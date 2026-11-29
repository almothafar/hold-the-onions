import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MantineProvider } from '@mantine/core'
import { describe, expect, it, vi } from 'vitest'
import App from 'src/App'
import { isLoggedIn } from 'src/services/authService'

// The gateway is the boundary. The login page asks it for trivia as soon as it shows.
vi.mock('src/services/apiService', () => ({
  fetchJoke: vi.fn(async () => 'A joke'),
  fetchTrivia: vi.fn(async () => 'A food fact'),
  login: vi.fn(),
  searchRecipe: vi.fn(),
}))

const html = document.documentElement

// The whole app opened at the given path, logged in unless the test says otherwise. env="test" turns off Mantine's
// transitions and portals.
const openApp = (path, { loggedIn = true } = {}) => {
  if (loggedIn) {
    localStorage.setItem('token', 'token-from-gateway')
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

const renderAppAt = async (path) => {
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
    expect(await isLoggedIn()).toBe(false)
  })
})
