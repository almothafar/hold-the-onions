import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MantineProvider } from '@mantine/core'
import { describe, expect, it, vi } from 'vitest'
import App from 'src/App'
import { isLoggedIn } from 'src/services/authService'

// The gateway is the boundary. The login page asks it for a joke as soon as it shows.
vi.mock('src/services/apiService', () => ({
  fetchJoke: vi.fn(async () => 'A joke'),
  login: vi.fn(),
  searchRecipe: vi.fn(),
}))

const html = document.documentElement

// The whole app, logged in, opened at the given path. env="test" turns off Mantine's transitions and portals.
const renderAppAt = async (path) => {
  localStorage.setItem('token', 'this-is-mock')
  window.history.pushState({}, '', path)
  render(
    <MantineProvider env="test">
      <App />
    </MantineProvider>,
  )
  // The layout and the search page are lazy: on a cold run, loading them can take longer than findBy's default second.
  await screen.findByText('Recipe Search', {}, { timeout: 5000 })
}

describe('the app shell', () => {
  it('shows the logo in the navbar, linking to the recipe list', async () => {
    await renderAppAt('/recipes/list')

    const navbar = screen.getByRole('navigation', { name: 'Main' })
    const logo = within(navbar).getByRole('link', { name: 'YUM Controller' })

    expect(logo).toHaveAttribute('href', '/recipes')
  })

  it('switches Mantine and CoreUI to the colour scheme chosen in the header', async () => {
    const user = userEvent.setup()
    await renderAppAt('/recipes/list')
    expect(html).toHaveAttribute('data-mantine-color-scheme', 'light')
    expect(html).toHaveAttribute('data-coreui-theme', 'light')

    await user.click(screen.getByRole('button', { name: 'Colour scheme' }))
    await user.click(screen.getByRole('menuitem', { name: 'Dark' }))

    expect(html).toHaveAttribute('data-mantine-color-scheme', 'dark')
    expect(html).toHaveAttribute('data-coreui-theme', 'dark')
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
