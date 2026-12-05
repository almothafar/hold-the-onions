import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MantineProvider } from '@mantine/core'
import { describe, expect, it } from 'vitest'
import RecipeSearchCard from 'src/views/recipes/RecipeSearchCard'
import type { Recipe } from 'src/services/types'

// A search result as the api returns it: search always includes nutrition.
const recipe: Recipe = {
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

const renderCard = (model = recipe) =>
  render(
    <MantineProvider env="test">
      <RecipeSearchCard model={model} />
    </MantineProvider>,
  )

// The photo has no accessible name on purpose, so it is found by its tag.
const recipePhoto = (container: HTMLElement) => container.querySelector('img')

// The text of each data cell in the row whose header matches.
const cellsOf = (header: string | RegExp) =>
  within(screen.getByRole('rowheader', { name: header }).closest('tr')!)
    .getAllByRole('cell')
    .map((cell) => cell.textContent)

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

  // Spoonacular's score, which it doesn't give every recipe.
  it('shows a dash for a rating the api leaves out', () => {
    renderCard({ ...recipe, rating: undefined })

    expect(cellsOf('Rating')).toEqual(['-'])
  })

  it('gives a rating too low for its bar as text, not as unknown', () => {
    renderCard({ ...recipe, rating: 2.47 })

    expect(cellsOf('Rating')).toEqual(['2%'])
    expect(screen.queryByRole('progressbar')).not.toBeInTheDocument()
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

  // One cell for the value and its unit: the card is narrow, and a third column's padding is what pushed "kcal" out of it.
  it('shows calories as Spoonacular sends them, with their unit, in one cell', () => {
    renderCard({ ...recipe, calories: 1234.56, calculatedCalories: 1222.56 })

    expect(cellsOf('Calories')).toEqual(['1234.56 kcal'])
    expect(cellsOf(/^Calculated/)).toEqual(['1222.56 kcal'])
  })

  it("shows a dash for calories the api doesn't know", () => {
    // The api leaves them out when a recipe has no nutrition data, or a calories nutrient without an amount.
    renderCard({ ...recipe, calories: undefined, calculatedCalories: undefined })

    expect(cellsOf('Calories')).toEqual(['- kcal'])
    expect(cellsOf(/^Calculated/)).toEqual(['- kcal'])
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
