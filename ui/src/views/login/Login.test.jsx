import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { describe, expect, it, vi } from 'vitest'
import { fetchJoke } from 'src/services/apiService'
import Login from 'src/views/login/Login'

// The gateway is the boundary; the joke is third-party text from Spoonacular.
vi.mock('src/services/apiService', () => ({ fetchJoke: vi.fn() }))

const renderLoginPage = () =>
  render(
    <MemoryRouter>
      <Login />
    </MemoryRouter>,
  )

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
})
