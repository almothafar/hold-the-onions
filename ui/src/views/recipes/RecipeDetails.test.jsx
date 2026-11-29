import { act, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MantineProvider } from '@mantine/core'
import { describe, expect, it, vi } from 'vitest'
import { fetchRecipeDetails } from 'src/services/apiService'
import { failedWith } from 'src/test/failedWith'
import RecipeDetails from 'src/views/recipes/RecipeDetails'

// The gateway is the boundary: everything up to the fetchRecipeDetails call is real.
vi.mock('src/services/apiService', async (importOriginal) => ({
  ...(await importOriginal()),
  fetchRecipeDetails: vi.fn(),
}))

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

const calculatedRow = () => rows().find(([header]) => header === 'Calculated')
const excludeBox = (name) => screen.getByRole('checkbox', { name: `Exclude ${name}` })
const recalculateButton = () => screen.getByRole('button', { name: 'Recalculate' })
// The row an ingredient's checkbox sits in: rows have no name of their own.
const ingredientRow = (name) => excludeBox(name).closest('tr')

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

describe('RecipeDetails excluding ingredients', () => {
  it('asks the api only on Recalculate, once, for the ticked names, and shows its calculated calories', async () => {
    const user = userEvent.setup()
    fetchRecipeDetails.mockResolvedValue({ ...recipe, calculatedCalories: 300 })
    renderDetails()

    await user.click(excludeBox('honey'))

    expect(fetchRecipeDetails).not.toHaveBeenCalled()
    expect(calculatedRow()).toEqual(['Calculated', 'Press Recalculate'])
    expect(ingredientRow('honey')).toHaveStyle({ textDecoration: 'line-through' })
    expect(ingredientRow('oats')).not.toHaveStyle({ textDecoration: 'line-through' })

    await user.click(recalculateButton())

    await waitFor(() => expect(calculatedRow()).toEqual(['Calculated', '300', 'kcal']))
    expect(fetchRecipeDetails).toHaveBeenCalledExactlyOnceWith(7, ['honey'])
    expect(recalculateButton()).toBeDisabled()
  })

  // The api excludes by name, ignoring case, as Spoonacular can list one ingredient twice.
  it('ticks ingredients named alike but for case together, and sends the name once', async () => {
    const user = userEvent.setup()
    fetchRecipeDetails.mockResolvedValue({ ...recipe, calculatedCalories: 300 })
    const honeyTwice = [...recipe.nutrition.ingredients, { name: 'Honey', amount: 1, unit: 'tsp' }]
    renderDetails({ ...recipe, nutrition: { ...recipe.nutrition, ingredients: honeyTwice } })

    await user.click(excludeBox('Honey'))

    expect(excludeBox('honey')).toBeChecked()
    expect(excludeBox('Honey')).toBeChecked()
    expect(excludeBox('oats')).not.toBeChecked()
    await user.click(recalculateButton())
    expect(fetchRecipeDetails).toHaveBeenCalledExactlyOnceWith(7, ['honey'])
  })

  it('shows the search result’s own value again, without asking, once nothing is ticked', async () => {
    const user = userEvent.setup()
    fetchRecipeDetails.mockResolvedValue({ ...recipe, calculatedCalories: 300 })
    renderDetails()
    await user.click(excludeBox('honey'))
    await user.click(recalculateButton())
    await waitFor(() => expect(calculatedRow()).toEqual(['Calculated', '300', 'kcal']))

    await user.click(excludeBox('honey'))

    expect(calculatedRow()).toEqual(['Calculated', '416', 'kcal'])
    expect(recalculateButton()).toBeDisabled()
    expect(fetchRecipeDetails).toHaveBeenCalledTimes(1)
  })

  it('shows - when the api can’t add calculated calories up', async () => {
    const user = userEvent.setup()
    fetchRecipeDetails.mockResolvedValue({ ...recipe, calculatedCalories: null })
    renderDetails()
    await user.click(excludeBox('honey'))

    await user.click(recalculateButton())

    await waitFor(() => expect(calculatedRow()).toEqual(['Calculated', '-', 'kcal']))
  })

  it('shows a value the api gave before without asking again', async () => {
    const user = userEvent.setup()
    fetchRecipeDetails
      .mockResolvedValueOnce({ ...recipe, calculatedCalories: 300 })
      .mockResolvedValueOnce({ ...recipe, calculatedCalories: 0 })
    renderDetails()
    await user.click(excludeBox('honey'))
    await user.click(recalculateButton())
    await waitFor(() => expect(calculatedRow()).toEqual(['Calculated', '300', 'kcal']))
    await user.click(excludeBox('oats'))
    await user.click(recalculateButton())
    await waitFor(() => expect(calculatedRow()).toEqual(['Calculated', '0', 'kcal']))

    await user.click(excludeBox('oats'))

    expect(calculatedRow()).toEqual(['Calculated', '300', 'kcal'])
    expect(recalculateButton()).toBeDisabled()
    expect(fetchRecipeDetails).toHaveBeenCalledTimes(2)
    expect(fetchRecipeDetails).toHaveBeenLastCalledWith(7, ['honey', 'oats'])
  })

  it('keeps an answer for the names it was asked for, though the ticks changed while it came', async () => {
    const user = userEvent.setup()
    let answer
    fetchRecipeDetails.mockReturnValueOnce(new Promise((resolve) => (answer = resolve)))
    renderDetails()
    await user.click(excludeBox('honey'))
    await user.click(recalculateButton())
    await user.click(excludeBox('oats'))

    await act(async () => answer({ ...recipe, calculatedCalories: 300 }))

    expect(calculatedRow()).toEqual(['Calculated', 'Press Recalculate'])
    expect(recalculateButton()).toBeEnabled()
    await user.click(excludeBox('oats'))
    expect(calculatedRow()).toEqual(['Calculated', '300', 'kcal'])
    expect(fetchRecipeDetails).toHaveBeenCalledExactlyOnceWith(7, ['honey'])
  })

  it.each([
    [
      429,
      { 'retry-after': '6' },
      'Too many recipe requests for now. Recalculating works again in 6 seconds.',
    ],
    [
      503,
      {},
      "Spoonacular's daily quota is used up. Recalculating works again after it resets at midnight UTC.",
    ],
    [500, {}, 'Calculated calories could not be updated. Please try again.'],
  ])(
    'says what a %i means, and lets Recalculate be pressed again',
    async (status, headers, message) => {
      const user = userEvent.setup()
      fetchRecipeDetails.mockRejectedValue(failedWith(status, headers))
      renderDetails()
      await user.click(excludeBox('honey'))

      await user.click(recalculateButton())

      expect(await screen.findByRole('alert')).toHaveTextContent(message)
      expect(calculatedRow()).toEqual(['Calculated', 'Press Recalculate'])
      expect(recalculateButton()).toBeEnabled()
    },
  )

  it('drops a failure’s message once the ticks change', async () => {
    const user = userEvent.setup()
    fetchRecipeDetails.mockRejectedValue(failedWith(429, { 'retry-after': '6' }))
    renderDetails()
    await user.click(excludeBox('honey'))
    await user.click(recalculateButton())
    await screen.findByRole('alert')

    await user.click(excludeBox('honey'))

    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(calculatedRow()).toEqual(['Calculated', '416', 'kcal'])
  })

  it('can’t exclude an ingredient without a name', () => {
    const withNameless = [...recipe.nutrition.ingredients, { amount: 1, unit: 'pinch' }]
    renderDetails({ ...recipe, nutrition: { ...recipe.nutrition, ingredients: withNameless } })

    expect(screen.getByRole('checkbox', { name: 'Unnamed' })).toBeDisabled()
    expect(excludeBox('honey')).toBeEnabled()
  })

  it('offers nothing to exclude for a recipe without an ingredient list', () => {
    renderDetails({ ...recipe, nutrition: { ...recipe.nutrition, ingredients: null } })

    expect(screen.queryByRole('button', { name: 'Recalculate' })).not.toBeInTheDocument()
    expect(screen.queryByRole('checkbox')).not.toBeInTheDocument()
  })
})
