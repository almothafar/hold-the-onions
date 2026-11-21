import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MantineProvider } from '@mantine/core'
import { describe, expect, it } from 'vitest'
import RecipeSearchCard from 'src/views/recipes/RecipeSearchCard'

// A search result as the api returns it: search always includes nutrition.
const recipe = {
  id: 7,
  title: 'Honey Oat Porridge',
  image: 'https://img.example/7.jpg',
  calories: 428,
  calculatedCalories: 416,
  rating: 81.6,
  readyInMinutes: 25,
  glutenFree: true,
  nutrition: { ingredients: [], nutrients: [] },
}

const renderCard = () =>
  render(
    <MantineProvider env="test">
      <RecipeSearchCard model={recipe} />
    </MantineProvider>,
  )

// The photo has no accessible name on purpose, so it is found by its tag.
const recipePhoto = (container) => container.querySelector('img')

describe('RecipeSearchCard', () => {
  it('leaves the photo unnamed, since the title below it names the recipe', () => {
    const { container } = renderCard()

    expect(recipePhoto(container)).toHaveAttribute('alt', '')
    expect(screen.getByRole('heading', { name: 'Honey Oat Porridge' })).toBeInTheDocument()
  })

  it('names the rating bar and gives its value', () => {
    renderCard()

    const rating = screen.getByRole('progressbar', { name: 'Rating' })

    expect(rating).toHaveAttribute('aria-valuenow', '81.6')
    expect(rating).toHaveTextContent('82%')
  })

  it('explains calculated calories when the info button gets keyboard focus', async () => {
    const user = userEvent.setup()
    renderCard()
    const info = screen.getByRole('button', { name: 'About calculated calories' })

    for (let presses = 0; presses < 5 && document.activeElement !== info; presses++) {
      await user.tab()
    }
    expect(info).toHaveFocus()

    const hint = await screen.findByRole('tooltip')
    expect(hint).toHaveTextContent(/summing calories from ingredients/)
    expect(info).toHaveAccessibleDescription(/summing calories from ingredients/)
  })

  it('closes the details with a named close button', async () => {
    const user = userEvent.setup()
    renderCard()
    await user.click(screen.getByRole('button', { name: 'Recipe Details' }))
    const details = await screen.findByRole('dialog', { name: 'Recipe Details' })

    await user.click(screen.getByRole('button', { name: 'Close' }))

    await waitFor(() => expect(details).not.toBeInTheDocument())
  })
})
