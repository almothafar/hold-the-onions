import { act, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MantineProvider } from '@mantine/core'
import { describe, expect, it, vi } from 'vitest'
import { fetchRecipeDetails } from 'src/services/apiService'
import { failedWith } from 'src/test/failedWith'
import RecipeDetails from 'src/views/recipes/RecipeDetails'
import type { Nutrient, Recipe } from 'src/services/types'

// The gateway is the boundary: everything up to the fetchRecipeDetails call is real.
vi.mock('src/services/apiService', async (importOriginal) => ({
  ...(await importOriginal<typeof import('src/services/apiService')>()),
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
      { id: 8121, name: 'oats', amount: 80, unit: 'g' },
      { id: 19296, name: 'honey', amount: 2, unit: 'tbsp' },
    ],
    nutrients: [
      { name: 'Sugar', amount: 31, unit: 'g' },
      { name: 'Calories', amount: 428, unit: 'kcal' },
    ],
  },
} satisfies Recipe

const renderDetails = (model: Recipe = recipe) =>
  render(
    <MantineProvider env="test">
      <RecipeDetails model={model} />
    </MantineProvider>,
  )

// Every table row, as the text of its cells.
const rows = () =>
  screen
    .getAllByRole<HTMLTableRowElement>('row')
    .map((row) => [...row.cells].map((cell) => cell.textContent))

const calculatedRow = () => rows().find(([header]) => header === 'Calculated')
const excludeBox = (name: string) => screen.getByRole('checkbox', { name: `Exclude ${name}` })
const recalculateButton = () => screen.getByRole('button', { name: 'Recalculate' })
// The row an ingredient's checkbox sits in: rows have no name of their own.
const ingredientRow = (name: string) => excludeBox(name).closest('tr')
// The photo has no accessible name on purpose, so it is found by its tag.
const recipePhoto = (container: HTMLElement) => container.querySelector('img')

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

  it("shows - for gluten free when the api doesn't say", () => {
    renderDetails({ ...recipe, glutenFree: undefined })

    const row = screen.getByRole('row', { name: /Gluten Free/ })

    expect(rows()).toContainEqual(['Gluten Free', '-'])
    expect(within(row).queryByRole('img')).not.toBeInTheDocument()
  })

  it('leaves the photo unnamed, since the title below it names the recipe', () => {
    const { container } = renderDetails()

    expect(recipePhoto(container)).toHaveAttribute('alt', '')
  })

  it('leaves the order of the recipe it was given alone', () => {
    renderDetails()

    const names = (items: Nutrient[]) => items.map((item) => item.name)
    expect(names(recipe.nutrition.ingredients)).toEqual(['oats', 'honey'])
    expect(names(recipe.nutrition.nutrients)).toEqual(['Sugar', 'Calories'])
  })

  it('shows - for calories and calculated calories, and no ingredients or nutrients, for a recipe without nutrition data', () => {
    // The api leaves out what a recipe lacks.
    renderDetails({
      ...recipe,
      nutrition: undefined,
      calories: undefined,
      calculatedCalories: undefined,
    })

    expect(rows().slice(1, 3)).toEqual([
      ['Calories', '-', 'kcal'],
      ['Calculated', '-', 'kcal'],
    ])
    expect(rows().slice(-2)).toEqual([['None listed'], ['None listed']])
  })

  // Spoonacular's score, which it doesn't give every recipe.
  it('shows - for a rating the api leaves out', () => {
    renderDetails({ ...recipe, rating: undefined })

    expect(rows()).toContainEqual(['Rating', '-'])
  })

  // The api leaves a missing name out of its answer; '' is covered too. A nameless last item is the case that used to
  // throw.
  it.each<[string, Nutrient]>([
    ['left out', {}],
    ['empty', { name: '' }],
  ])('lists ingredients and nutrients whose name is %s last, as Unnamed', (_, noName) => {
    renderDetails({
      ...recipe,
      nutrition: {
        ingredients: [
          { ...noName, id: 1, amount: 1, unit: 'pinch' },
          ...recipe.nutrition.ingredients,
          { ...noName, id: 2, amount: 3, unit: 'g' },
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

  // A count, such as eggs, can come without a unit: the api leaves a missing one out, and '' is covered too. A Calories
  // nutrient without an amount is why the api can leave a recipe's calories out.
  it.each<[string, Nutrient]>([
    ['left out', {}],
    ['empty', { unit: '' }],
  ])(
    "shows - for a missing amount, and stretches an amount whose unit is %s over the unit's column",
    (_, noUnit) => {
      renderDetails({
        ...recipe,
        nutrition: {
          ingredients: [
            ...recipe.nutrition.ingredients,
            { ...noUnit, id: 1123, name: 'egg', amount: 2 },
          ],
          nutrients: [{ name: 'Calories', unit: 'kcal' }],
        },
      })

      expect(rows().slice(-4)).toEqual([
        ['egg', '2'],
        ['honey', '2', 'tbsp'],
        ['oats', '80', 'g'],
        ['Calories', '-', 'kcal'],
      ])
      expect(ingredientRow('egg')?.cells[1]).toHaveAttribute('colspan', '2')
    },
  )

  it("credits the recipe's source, linked to the recipe's page there", () => {
    renderDetails({
      ...recipe,
      sourceName: 'Foodista',
      sourceUrl: 'https://www.foodista.com/recipe/7',
    })

    expect(rows()).toContainEqual(['Source', 'Foodista'])
    const link = screen.getByRole('link', { name: 'Foodista' })
    expect(link).toHaveAttribute('href', 'https://www.foodista.com/recipe/7')
    expect(link).toHaveAttribute('target', '_blank')
  })

  it('names a source without a name by its host', () => {
    renderDetails({ ...recipe, sourceUrl: 'https://www.foodista.com/recipe/7' })

    expect(screen.getByRole('link', { name: 'www.foodista.com' })).toHaveAttribute(
      'href',
      'https://www.foodista.com/recipe/7',
    )
  })

  it.each(['javascript:alert(1)', 'data:text/html,hello', 'not a url'])(
    'names the source without linking %s, which is no web page',
    (sourceUrl) => {
      renderDetails({ ...recipe, sourceName: 'Foodista', sourceUrl })

      expect(rows()).toContainEqual(['Source', 'Foodista'])
      expect(screen.queryByRole('link')).not.toBeInTheDocument()
    },
  )

  it('shows no source for a recipe without one', () => {
    renderDetails({ ...recipe, sourceName: ' ' })

    expect(rows().map(([header]) => header)).not.toContain('Source')
  })

  it('says its figures can be wrong, so no one relies on them for an allergy or a diet', () => {
    renderDetails()

    expect(
      screen.getByText(/can be wrong: don't rely on them for an allergy or a diet/),
    ).toBeVisible()
  })

  it('lists the nutrients of a recipe without an ingredient list', () => {
    renderDetails({ ...recipe, nutrition: { ...recipe.nutrition, ingredients: undefined } })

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
    vi.mocked(fetchRecipeDetails).mockResolvedValue({ ...recipe, calculatedCalories: 300 })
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
    vi.mocked(fetchRecipeDetails).mockResolvedValue({ ...recipe, calculatedCalories: 300 })
    const honeyTwice = [
      ...recipe.nutrition.ingredients,
      { id: 19296, name: 'Honey', amount: 1, unit: 'tsp' },
    ]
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
    vi.mocked(fetchRecipeDetails).mockResolvedValue({ ...recipe, calculatedCalories: 300 })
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
    vi.mocked(fetchRecipeDetails).mockResolvedValue({ ...recipe, calculatedCalories: undefined })
    renderDetails()
    await user.click(excludeBox('honey'))

    await user.click(recalculateButton())

    await waitFor(() => expect(calculatedRow()).toEqual(['Calculated', '-', 'kcal']))
  })

  it('shows a value the api gave before without asking again', async () => {
    const user = userEvent.setup()
    vi.mocked(fetchRecipeDetails)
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
    let answer: (details: Recipe) => void = () => {}
    vi.mocked(fetchRecipeDetails).mockReturnValueOnce(new Promise((resolve) => (answer = resolve)))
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
      vi.mocked(fetchRecipeDetails).mockRejectedValue(failedWith(status, headers))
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
    vi.mocked(fetchRecipeDetails).mockRejectedValue(failedWith(429, { 'retry-after': '6' }))
    renderDetails()
    await user.click(excludeBox('honey'))
    await user.click(recalculateButton())
    await screen.findByRole('alert')

    await user.click(excludeBox('honey'))

    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(calculatedRow()).toEqual(['Calculated', '416', 'kcal'])
  })

  it('can’t exclude an ingredient without a name', () => {
    const withNameless = [...recipe.nutrition.ingredients, { id: 1, amount: 1, unit: 'pinch' }]
    renderDetails({ ...recipe, nutrition: { ...recipe.nutrition, ingredients: withNameless } })

    expect(screen.getByRole('checkbox', { name: 'Unnamed' })).toBeDisabled()
    expect(excludeBox('honey')).toBeEnabled()
  })

  it('offers nothing to exclude for a recipe without an ingredient list', () => {
    renderDetails({ ...recipe, nutrition: { ...recipe.nutrition, ingredients: undefined } })

    expect(screen.queryByRole('button', { name: 'Recalculate' })).not.toBeInTheDocument()
    expect(screen.queryByRole('checkbox')).not.toBeInTheDocument()
  })
})
