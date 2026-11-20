import { render, screen } from '@testing-library/react'
import { MantineProvider } from '@mantine/core'
import { describe, expect, it } from 'vitest'
import RecipeDetails from 'src/views/recipes/RecipeDetails'

// A recipe as the api returns it, with ingredients and nutrients out of order and no cooking time.
const recipe = {
  id: 7,
  title: 'Honey Oat Porridge',
  image: 'https://img.example/7.jpg',
  calories: 428,
  calculatedCalories: 416,
  rating: 81.6,
  readyInMinutes: 25,
  preparationMinutes: 10,
  glutenFree: true,
  nutrition: {
    ingredients: [
      { name: 'oats', amount: 80, unit: 'g' },
      { name: 'honey', amount: 2, unit: 'tbsp' },
    ],
    nutrients: [
      { name: 'Sugar', amount: 31, unit: 'g' },
      { name: 'Calories', amount: 428, unit: 'kcal' },
    ],
  },
}

const renderDetails = () =>
  render(
    <MantineProvider env="test">
      <RecipeDetails model={recipe} />
    </MantineProvider>,
  )

// Every table row, as the text of its cells.
const rows = () =>
  screen.getAllByRole('row').map((row) => [...row.cells].map((cell) => cell.textContent))

describe('RecipeDetails', () => {
  it('shows the recipe, then its ingredients and nutrients sorted by name', () => {
    renderDetails()

    expect(screen.getByText('Honey Oat Porridge')).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Ingredients' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Nutrient' })).toBeInTheDocument()
    expect(rows()).toEqual([
      ['ID', '7'],
      ['Calories', '428', 'kcal'],
      ['Calculated', '416', 'kcal'],
      ['Rating', '82%'],
      ['Preparation Time', '10', 'Minutes'],
      ['Cooking Time', '-', 'Minutes'],
      ['Ready In', '25', 'Minutes'],
      ['Gluten Free', ''],
      ['honey', '2', 'tbsp'],
      ['oats', '80', 'g'],
      ['Calories', '428', 'kcal'],
      ['Sugar', '31', 'g'],
    ])
  })
})
