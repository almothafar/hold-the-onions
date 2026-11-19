import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { searchRecipe } from 'src/services/apiService'
import { userLogin } from 'src/services/authService'
import RecipeSearch from 'src/views/recipes/RecipeSearch'

// The gateway is the boundary: everything up to the searchRecipe call is real.
vi.mock('src/services/apiService', async (importOriginal) => ({
  ...(await importOriginal()),
  searchRecipe: vi.fn(),
}))

// The search as the gateway receives it: axios leaves out undefined params and sends the rest as strings.
const sentSearch = () => {
  const [query, options] = searchRecipe.mock.lastCall
  const params = Object.entries({ query, ...options }).filter(([, value]) => value !== undefined)
  return Object.fromEntries(params.map(([name, value]) => [name, String(value)]))
}

// A search result as the api returns it: search always includes nutrition.
const recipe = (id) => ({
  id,
  title: `Recipe ${id}`,
  calories: 250,
  calculatedCalories: 240,
  rating: 60,
  readyInMinutes: 30,
  nutrition: { ingredients: [], nutrients: [] },
})

// Answers like the gateway would for a query matching `total` recipes: the requested page of them.
const matchingRecipes = (total) =>
  searchRecipe.mockImplementation(async (query, { pageNo, pageSize }) => {
    const first = (pageNo - 1) * pageSize
    const count = Math.max(0, Math.min(pageSize, total - first))
    const result = Array.from({ length: count }, (_, index) => recipe(first + index + 1))
    return { result, total, pageSize, pageNo: Number(pageNo) }
  })

// The form has no labels yet (#40), so a field is found through the text beside it.
const field = (name) => screen.getByText(name).parentElement

const pagination = () => screen.getByRole('navigation')
const pageControls = () =>
  within(pagination())
    .getAllByRole('listitem')
    .map((item) => item.textContent)
const pageControl = (text) => within(pagination()).getByText(text)
const currentPage = () => within(pagination()).getByRole('listitem', { current: 'page' })

const renderSearchPage = async () => {
  const user = userEvent.setup()
  render(<RecipeSearch />)
  await screen.findByText('Recipe Search')
  return user
}

const search = async (user, query) => {
  await user.type(within(field('Query')).getByRole('textbox'), query)
  await user.click(screen.getByRole('button', { name: 'Search' }))
}

describe('RecipeSearch', () => {
  beforeEach(async () => {
    await userLogin('tester', 'secret1')
    matchingRecipes(0)
  })

  it('searches the first page for the query alone when no option is chosen', async () => {
    const user = await renderSearchPage()

    await search(user, 'honey')

    expect(sentSearch()).toEqual({ query: 'honey', pageNo: '1', pageSize: '12' })
  })

  it('needs a query of at least three characters before it searches', async () => {
    const user = await renderSearchPage()
    const queryInput = within(field('Query')).getByRole('textbox')
    const searchButton = screen.getByRole('button', { name: 'Search' })

    await user.type(queryInput, 'ho')
    expect(searchButton).toBeDisabled()

    await user.type(queryInput, 'n')
    expect(searchButton).toBeEnabled()
  })

  it('sends the chosen sort, meal type and calorie range with the query', async () => {
    const user = await renderSearchPage()

    await user.selectOptions(within(field('Sort By')).getByRole('combobox'), 'Calories (Desc)')
    await user.selectOptions(within(field('Meal Type')).getByRole('combobox'), 'Dessert')
    await user.selectOptions(within(field('Min Calories')).getByRole('combobox'), '100')
    await user.selectOptions(within(field('Max Calories')).getByRole('combobox'), '400')
    await search(user, 'honey')

    expect(sentSearch()).toEqual({
      query: 'honey',
      pageNo: '1',
      pageSize: '12',
      sortBy: 'calories',
      sortOrder: 'desc',
      mealType: 'dessert',
      minCalories: '100',
      maxCalories: '400',
    })
  })

  // The page window and paging after the form was edited are #22's to test.
  describe('pagination', () => {
    it('offers only a disabled first page before there are results', async () => {
      await renderSearchPage()

      expect(pageControls()).toEqual(['Previous', '1', 'Next'])
      expect(pageControl('Previous')).toHaveAttribute('aria-disabled', 'true')
      expect(pageControl('1')).toHaveAttribute('aria-disabled', 'true')
      expect(pageControl('Next')).toHaveAttribute('aria-disabled', 'true')
    })

    it('shows a page for each page of results, with the first one current', async () => {
      matchingRecipes(36)
      const user = await renderSearchPage()

      await search(user, 'honey')

      await waitFor(() => expect(pageControls()).toEqual(['Previous', '1', '2', '3', 'Next']))
      expect(currentPage()).toHaveTextContent('1')
    })

    it('asks for the clicked page with the same query and options, and makes it current', async () => {
      matchingRecipes(36)
      const user = await renderSearchPage()
      await user.selectOptions(within(field('Sort By')).getByRole('combobox'), 'Time (Asc)')
      await search(user, 'honey')

      await user.click(await within(pagination()).findByText('2'))

      expect(sentSearch()).toEqual({
        query: 'honey',
        pageNo: '2',
        pageSize: '12',
        sortBy: 'time',
        sortOrder: 'asc',
      })
      await waitFor(() => expect(currentPage()).toHaveTextContent('2'))
    })

    it('moves one page forward with Next and one page back with Previous', async () => {
      matchingRecipes(36)
      const user = await renderSearchPage()
      await search(user, 'honey')
      await within(pagination()).findByText('3')

      await user.click(pageControl('Next'))
      expect(sentSearch()).toMatchObject({ query: 'honey', pageNo: '2' })
      await waitFor(() => expect(currentPage()).toHaveTextContent('2'))

      await user.click(pageControl('Previous'))
      expect(sentSearch()).toMatchObject({ query: 'honey', pageNo: '1' })
      await waitFor(() => expect(currentPage()).toHaveTextContent('1'))
    })

    // Only the disabled state: what stops a click today is CoreUI's pointer-events CSS, which jsdom does not load.
    it('disables Previous on the first page and Next on the last', async () => {
      matchingRecipes(36)
      const user = await renderSearchPage()
      await search(user, 'honey')
      await within(pagination()).findByText('3')

      expect(pageControl('Previous')).toHaveAttribute('aria-disabled', 'true')
      expect(pageControl('Next')).not.toHaveAttribute('aria-disabled')

      await user.click(pageControl('3'))
      await waitFor(() => expect(currentPage()).toHaveTextContent('3'))
      expect(pageControl('Previous')).not.toHaveAttribute('aria-disabled')
      expect(pageControl('Next')).toHaveAttribute('aria-disabled', 'true')
    })

    it('keeps the first and last of many pages in reach, with a gap between', async () => {
      matchingRecipes(240)
      const user = await renderSearchPage()

      await search(user, 'honey')

      expect(await within(pagination()).findByText('20')).toBeInTheDocument()
      expect(pageControl('1')).toBeInTheDocument()
      expect(pageControl('...')).toBeInTheDocument()
      expect(within(pagination()).queryByText('10')).not.toBeInTheDocument()
    })
  })
})
