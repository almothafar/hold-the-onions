import { render, screen, within } from '@testing-library/react'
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

const renderDetails = (model = recipe) =>
  render(
    <MantineProvider env="test">
      <RecipeDetails model={model} />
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

  it.each([
    [true, 'Yes'],
    [false, 'No'],
  ])('says in words whether the recipe is gluten free (%s)', (glutenFree, answer) => {
    renderDetails({ ...recipe, glutenFree })

    const row = screen.getByRole('row', { name: /Gluten Free/ })

    expect(within(row).getByRole('img', { name: answer })).toBeInTheDocument()
  })

  it('leaves the photo unnamed, since the title below it names the recipe', () => {
    const { container } = renderDetails()

    expect(container.querySelector('img')).toHaveAttribute('alt', '')
  })

  it('leaves the order of the recipe it was given alone', () => {
    renderDetails()

    const names = (items) => items.map((item) => item.name)
    expect(names(recipe.nutrition.ingredients)).toEqual(['oats', 'honey'])
    expect(names(recipe.nutrition.nutrients)).toEqual(['Sugar', 'Calories'])
  })

  it('says there are no ingredients or nutrients for a recipe without nutrition data', () => {
    // The api sends what a recipe lacks as null.
    renderDetails({ ...recipe, nutrition: null, calories: null, calculatedCalories: null })

    expect(rows().slice(-2)).toEqual([['None listed'], ['None listed']])
  })

  // The api leaves a missing name out of its answer; null and '' are covered too. A nameless last item is the case
  // that used to throw.
  it.each([
    ['left out', {}],
    ['null', { name: null }],
    ['empty', { name: '' }],
  ])('lists ingredients and nutrients whose name is %s last, as Unnamed', (_, noName) => {
    renderDetails({
      ...recipe,
      nutrition: {
        ingredients: [
          { ...noName, amount: 1, unit: 'pinch' },
          ...recipe.nutrition.ingredients,
          { ...noName, amount: 3, unit: 'g' },
        ],
        nutrients: [...recipe.nutrition.nutrients, { ...noName, amount: 5, unit: 'mg' }],
      },
    })

    expect(rows().slice(-7)).toEqual([
      ['honey', '2', 'tbsp'],
      ['oats', '80', 'g'],
      ['Unnamed', '1', 'pinch'],
      ['Unnamed', '3', 'g'],
      ['Calories', '428', 'kcal'],
      ['Sugar', '31', 'g'],
      ['Unnamed', '5', 'mg'],
    ])
  })

  it('lists the nutrients of a recipe without an ingredient list', () => {
    renderDetails({ ...recipe, nutrition: { ...recipe.nutrition, ingredients: null } })

    expect(rows().slice(-3)).toEqual([
      ['None listed'],
      ['Calories', '428', 'kcal'],
      ['Sugar', '31', 'g'],
    ])
  })
})
