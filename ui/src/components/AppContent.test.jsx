import { useState } from 'react'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MantineProvider } from '@mantine/core'
import { Link, MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import AppContent from 'src/components/AppContent'

// The one page stands in for the recipe list; each test says whether it has a rendering bug.
const page = vi.hoisted(() => ({ broken: false }))

const Page = () => {
  const [clicks, setClicks] = useState(0)
  if (page.broken) {
    throw new Error('A rendering bug')
  }
  return (
    <button type="button" onClick={() => setClicks(clicks + 1)}>
      Clicked {clicks} times
    </button>
  )
}

// vi.mock runs before Page is defined, so the route reaches it only when it renders.
vi.mock('src/routes', () => ({ default: [{ path: '/list', element: () => <Page /> }] }))

// The page area under the layout's route, next to a menu like the navbar's: its link goes to /recipes, which redirects to the list.
const renderContent = () =>
  render(
    <MantineProvider env="test">
      <MemoryRouter initialEntries={['/recipes/list']}>
        <Routes>
          <Route
            path="/recipes/*"
            element={
              <>
                <nav>
                  <Link to="/recipes">Recipe List</Link>
                  <Link to="/recipes/list?page=2">Page 2</Link>
                </nav>
                <AppContent />
              </>
            }
          />
        </Routes>
      </MemoryRouter>
    </MantineProvider>,
  )

const brokenPageMessage = () => screen.queryByRole('alert')

describe('the page area', () => {
  beforeEach(() => {
    page.broken = false
  })

  describe('when the page throws while rendering', () => {
    beforeEach(() => {
      page.broken = true
      // React logs the caught error; the test expects it.
      vi.spyOn(console, 'error').mockImplementation(() => {})
    })

    afterEach(() => {
      vi.restoreAllMocks()
    })

    it('says the page could not be shown, and keeps the menu', () => {
      renderContent()

      expect(brokenPageMessage()).toHaveTextContent('Something went wrong')
      expect(screen.getByRole('link', { name: 'Recipe List' })).toBeInTheDocument()
    })

    it('shows the page again from the menu', async () => {
      renderContent()
      page.broken = false

      await userEvent.click(screen.getByRole('link', { name: 'Recipe List' }))

      expect(brokenPageMessage()).not.toBeInTheDocument()
      expect(screen.getByRole('button', { name: 'Clicked 0 times' })).toBeInTheDocument()
    })
  })

  it('leaves a page that works as it is when only its address changes', async () => {
    renderContent()
    await userEvent.click(screen.getByRole('button', { name: 'Clicked 0 times' }))

    await userEvent.click(screen.getByRole('link', { name: 'Page 2' }))

    expect(screen.getByRole('button', { name: 'Clicked 1 times' })).toBeInTheDocument()
  })
})
