import { act, render, screen, waitFor, within } from '@testing-library/react'
import userEvent, { type UserEvent } from '@testing-library/user-event'
import { MantineProvider } from '@mantine/core'
import { AxiosError } from 'axios'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { searchRecipe } from 'src/services/apiService'
import { failedWith } from 'src/test/failedWith'
import RecipeSearch from 'src/views/recipes/RecipeSearch'
import type { PaginatedResponse, Recipe } from 'src/services/types'

// The gateway is the boundary: everything up to the searchRecipe call is real. The refresh cookie holds a login, so the
// page opens logged in, as after a reload.
vi.mock('src/services/apiService', async (importOriginal) => ({
  ...(await importOriginal<typeof import('src/services/apiService')>()),
  refresh: vi.fn(async () => ({ accessToken: 'token-from-gateway', expiresIn: 900 })),
  searchRecipe: vi.fn(),
}))

// The search as the gateway receives it: axios leaves out undefined params and sends the rest as strings.
const sentSearch = () => {
  const [query, options] = vi.mocked(searchRecipe).mock.lastCall!
  const params = Object.entries({ query, ...options }).filter(([, value]) => value !== undefined)
  return Object.fromEntries(params.map(([name, value]) => [name, String(value)]))
}

// A search result as the api returns it: search always includes nutrition.
const recipe = (id: number): Recipe => ({
  id,
  title: `Recipe ${id}`,
  calories: 250,
  calculatedCalories: 240,
  rating: 60,
  readyInMinutes: 30,
  nutrition: { ingredients: [], nutrients: [] },
})

// The gateway answers as if the query found `total` recipes, with the page that was asked for. The last page is the one
// with the last result, unless `lastPageNo` comes before it, as the api sends when Spoonacular can't reach that far.
const searchFinds = (total: number, lastPageNo?: number) =>
  vi.mocked(searchRecipe).mockImplementation(async (query, options = {}) => {
    const { pageNo = 1, pageSize = 12 } = options
    const first = (pageNo - 1) * pageSize
    const count = Math.max(0, Math.min(pageSize, total - first))
    const result = Array.from({ length: count }, (_, index) => recipe(first + index + 1))
    const last = lastPageNo ?? Math.max(1, Math.ceil(total / pageSize))
    return { result, total, pageSize, pageNo, lastPageNo: last }
  })

// Holds the gateway's answer back until the test lets it through, or fails it.
const searchWaits = () => {
  let answer: (response: PaginatedResponse<Recipe>) => void = () => {}
  let fail: (error: unknown) => void = () => {}
  vi.mocked(searchRecipe).mockImplementationOnce(
    () =>
      new Promise((resolve, reject) => {
        answer = resolve
        fail = reject
      }),
  )
  const respond = (response: PaginatedResponse<Recipe>) => answer(response)
  respond.fail = (error: unknown) => fail(error)
  return respond
}

// Chrome takes focus off a control once it is disabled and leaves it on the page; jsdom keeps it where it was. The
// tests drop it as Chrome does, while the search is on its way.
const browserDropsFocus = () =>
  act(() => {
    if (document.activeElement instanceof HTMLElement) {
      document.activeElement.blur()
    }
  })

const queryInput = () => screen.getByRole('textbox', { name: 'Query' })
const searchButton = () => screen.getByRole('button', { name: 'Search' })
const resultsHeading = () => screen.getByText('Result')
const selectField = (name: string) => screen.getByRole('combobox', { name })

const pagination = () => screen.getByRole('navigation', { name: 'Pages' })
// The page numbers, then Previous and Next by their labels, in the order they show.
const pageControlLabels = () =>
  within(pagination())
    .getAllByRole('button')
    .map((control) => control.getAttribute('aria-label') ?? control.textContent)
const pageControl = (name: string) => within(pagination()).getByRole('button', { name })
const currentPage = () => within(pagination()).getByRole('button', { current: 'page' })

const renderSearchPage = async () => {
  const user = userEvent.setup()
  render(
    <MantineProvider env="test">
      <RecipeSearch />
    </MantineProvider>,
  )
  await screen.findByText('Recipe Search')
  return user
}

const search = async (user: UserEvent, query: string) => {
  await user.type(queryInput(), query)
  await user.click(screen.getByRole('button', { name: 'Search' }))
}

describe('RecipeSearch', () => {
  beforeEach(() => {
    searchFinds(0)
  })

  it('searches the first page for the query alone when no option is chosen', async () => {
    const user = await renderSearchPage()

    await search(user, 'honey')

    expect(sentSearch()).toEqual({ query: 'honey', pageNo: '1', pageSize: '12' })
  })

  it('needs a query of at least three characters before it searches', async () => {
    const user = await renderSearchPage()
    const searchButton = screen.getByRole('button', { name: 'Search' })

    await user.type(queryInput(), 'ho')
    expect(searchButton).toBeDisabled()

    await user.type(queryInput(), 'n')
    expect(searchButton).toBeEnabled()
  })

  it('does not count spaces toward the three characters', async () => {
    const user = await renderSearchPage()

    await user.type(queryInput(), '   {Enter}')
    expect(searchButton()).toBeDisabled()
    expect(searchRecipe).not.toHaveBeenCalled()

    await user.type(queryInput(), 'h o')
    expect(searchButton()).toBeDisabled()

    await user.type(queryInput(), 'n')
    expect(searchButton()).toBeEnabled()
  })

  it('sends the chosen sort, meal type and calorie range with the query', async () => {
    const user = await renderSearchPage()

    await user.selectOptions(selectField('Sort By'), 'Calories (Desc)')
    await user.selectOptions(selectField('Meal Type'), 'Dessert')
    await user.selectOptions(selectField('Min Calories'), '100')
    await user.selectOptions(selectField('Max Calories'), '400')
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

  it('leaves cleared options out of the next search', async () => {
    const user = await renderSearchPage()
    await user.selectOptions(selectField('Sort By'), 'Time (Asc)')
    await user.selectOptions(selectField('Meal Type'), 'Drink')

    await user.click(screen.getByRole('button', { name: 'Clear' }))
    await search(user, 'honey')

    expect(sentSearch()).toEqual({ query: 'honey', pageNo: '1', pageSize: '12' })
  })

  it.each([
    ['Sort By', 'Time (Asc)', '---'],
    ['Meal Type', 'Drink', 'N/A'],
    ['Min Calories', '50', '0'],
    ['Max Calories', '200', 'Unlimited'],
  ])('sends no %s after choosing %s and going back to %s', async (name, choice, placeholder) => {
    const user = await renderSearchPage()
    await user.selectOptions(selectField(name), choice)
    await user.selectOptions(selectField(name), placeholder)

    await search(user, 'honey')

    expect(sentSearch()).toEqual({ query: 'honey', pageNo: '1', pageSize: '12' })
  })

  it('does not search again until the query or an option changes', async () => {
    const user = await renderSearchPage()
    const searchButton = screen.getByRole('button', { name: 'Search' })
    await search(user, 'honey')

    await waitFor(() => expect(searchButton).toBeDisabled())

    await user.selectOptions(selectField('Meal Type'), 'Drink')
    expect(searchButton).toBeEnabled()
  })

  it('searches the same query again once Clear has taken its options away', async () => {
    const user = await renderSearchPage()
    await user.selectOptions(selectField('Sort By'), 'Time (Asc)')
    await search(user, 'honey')
    await screen.findByText('No Result found for query "honey"')

    await user.click(screen.getByRole('button', { name: 'Clear' }))
    await user.type(queryInput(), 'honey')
    await user.click(searchButton())

    expect(sentSearch()).toEqual({ query: 'honey', pageNo: '1', pageSize: '12' })
  })

  it('does not count an option changed and changed back as a change', async () => {
    const user = await renderSearchPage()
    await search(user, 'honey')
    await screen.findByText('No Result found for query "honey"')

    await user.selectOptions(selectField('Meal Type'), 'Drink')
    await user.selectOptions(selectField('Meal Type'), 'N/A')

    expect(searchButton()).toBeDisabled()
  })

  describe('while a search is on its way', () => {
    it('disables the form until the answer comes', async () => {
      const user = await renderSearchPage()
      const answer = searchWaits()

      await search(user, 'honey')

      expect(screen.getByRole('button', { name: 'Search' })).toBeDisabled()
      expect(screen.getByRole('button', { name: 'Clear' })).toBeDisabled()
      expect(queryInput()).toBeDisabled()
      expect(selectField('Sort By')).toBeDisabled()

      answer({ result: [recipe(1)], total: 1, pageSize: 12, pageNo: 1, lastPageNo: 1 })

      await waitFor(() => expect(queryInput()).toBeEnabled())
      expect(selectField('Sort By')).toBeEnabled()
    })

    it('disables the pages until the page asked for comes', async () => {
      searchFinds(36)
      const user = await renderSearchPage()
      await search(user, 'honey')
      await within(pagination()).findByRole('button', { name: '3' })
      const answer = searchWaits()

      await user.click(pageControl('2'))

      expect(pageControl('3')).toBeDisabled()
      expect(pageControl('Next page')).toBeDisabled()

      answer({ result: [recipe(13)], total: 36, pageSize: 12, pageNo: 2, lastPageNo: 3 })

      await waitFor(() => expect(currentPage()).toHaveTextContent('2'))
      expect(pageControl('3')).toBeEnabled()
    })
  })

  describe('keyboard focus, once the answer is in', () => {
    it('goes back to the Query field you pressed Enter in', async () => {
      const user = await renderSearchPage()
      const answer = searchWaits()

      await user.type(queryInput(), 'honey{Enter}')
      browserDropsFocus()
      answer({ result: [recipe(1)], total: 1, pageSize: 12, pageNo: 1, lastPageNo: 1 })

      await waitFor(() => expect(queryInput()).toHaveFocus())
    })

    it('goes to the results when the Search button you used stays disabled', async () => {
      const user = await renderSearchPage()
      await user.type(queryInput(), 'honey')
      const answer = searchWaits()

      searchButton().focus()
      await user.keyboard('{Enter}')
      browserDropsFocus()
      answer({ result: [recipe(1)], total: 1, pageSize: 12, pageNo: 1, lastPageNo: 1 })

      await waitFor(() => expect(resultsHeading()).toHaveFocus())
      expect(searchButton()).toBeDisabled()
    })

    it('goes back to Search when the search fails, so it can be sent again', async () => {
      const user = await renderSearchPage()
      await user.type(queryInput(), 'honey')
      const answer = searchWaits()

      searchButton().focus()
      await user.keyboard('{Enter}')
      browserDropsFocus()
      answer.fail(new Error('Request failed with status code 500'))

      await screen.findByRole('alert')
      await waitFor(() => expect(searchButton()).toHaveFocus())
    })

    it('goes to the page you asked for, though the window of pages moved under it', async () => {
      searchFinds(240)
      const user = await renderSearchPage()
      await search(user, 'honey')
      await within(pagination()).findByRole('button', { name: '20' })
      const answer = searchWaits()

      await user.click(pageControl('6'))
      browserDropsFocus()
      answer({ result: [recipe(61)], total: 240, pageSize: 12, pageNo: 6, lastPageNo: 20 })

      await waitFor(() => expect(currentPage()).toHaveFocus())
      expect(currentPage()).toHaveTextContent('6')
    })

    it('stays on Next while there are pages after this one', async () => {
      searchFinds(36)
      const user = await renderSearchPage()
      await search(user, 'honey')
      await within(pagination()).findByRole('button', { name: '3' })
      const answer = searchWaits()

      await user.click(pageControl('Next page'))
      browserDropsFocus()
      answer({ result: [recipe(13)], total: 36, pageSize: 12, pageNo: 2, lastPageNo: 3 })

      await waitFor(() => expect(pageControl('Next page')).toHaveFocus())
    })
  })

  describe('when the search fails', () => {
    it('says so', async () => {
      vi.mocked(searchRecipe).mockRejectedValue(new Error('Request failed with status code 500'))
      const user = await renderSearchPage()

      await search(user, 'honey')

      expect(await screen.findByRole('alert')).toHaveTextContent('Search failed')
      expect(queryInput()).toBeEnabled()
    })

    it('says the daily quota is used up, and when it resets, when the api answers 503', async () => {
      vi.mocked(searchRecipe).mockRejectedValue(failedWith(503))
      const user = await renderSearchPage()

      await search(user, 'honey')

      const alert = await screen.findByRole('alert')
      expect(alert).toHaveTextContent('The daily quota for recipe searches is used up.')
      expect(alert).toHaveTextContent('Searching works again after it resets at midnight UTC.')
      expect(alert).not.toHaveTextContent('Please try again')
    })

    it.each([
      ['1', 'in 1 second'],
      ['6', 'in 6 seconds'],
      ['61', 'in 2 minutes'],
      ['2700', 'in 45 minutes'],
      ['3601', 'in 2 hours'],
    ])(
      'says when searching works again after a 429 with Retry-After: %s',
      async (retryAfter, when) => {
        vi.mocked(searchRecipe).mockRejectedValue(failedWith(429, { 'retry-after': retryAfter }))
        const user = await renderSearchPage()

        await search(user, 'honey')

        const alert = await screen.findByRole('alert')
        expect(alert).toHaveTextContent(`Too many searches for now. Searching works again ${when}.`)
        expect(alert).not.toHaveTextContent('Please try again')
      },
    )

    // Spoonacular's own limit, which the api passes on, counts a minute's requests.
    it('says to wait about a minute after a 429 without Retry-After', async () => {
      vi.mocked(searchRecipe).mockRejectedValue(failedWith(429))
      const user = await renderSearchPage()

      await search(user, 'honey')

      const alert = await screen.findByRole('alert')
      expect(alert).toHaveTextContent(
        'Too many searches for now. Searching works again in about a minute.',
      )
    })

    it.each([
      ['502, a rejected key or a broken Spoonacular', failedWith(502)],
      ['504, a timeout', failedWith(504)],
      ['no answer at all', new AxiosError('Network Error', AxiosError.ERR_NETWORK)],
    ])('asks to try again after %s', async (_, error) => {
      vi.mocked(searchRecipe).mockRejectedValue(error)
      const user = await renderSearchPage()

      await search(user, 'honey')

      const alert = await screen.findByRole('alert')
      expect(alert).toHaveTextContent('The recipes could not be loaded. Please try again.')
      expect(alert).not.toHaveTextContent('quota')
    })

    it('keeps the page it had when the next page fails', async () => {
      searchFinds(36)
      const user = await renderSearchPage()
      await search(user, 'honey')
      await within(pagination()).findByRole('button', { name: '3' })
      vi.mocked(searchRecipe).mockRejectedValueOnce(new Error('timeout of 10000ms exceeded'))

      await user.click(pageControl('2'))

      await screen.findByRole('alert')
      expect(currentPage()).toHaveTextContent('1')
      expect(screen.getByText('Recipe 1')).toBeInTheDocument()
    })

    it('stops saying so once a search succeeds', async () => {
      vi.mocked(searchRecipe).mockRejectedValueOnce(new Error('Network Error'))
      const user = await renderSearchPage()
      await search(user, 'honey')
      await screen.findByRole('alert')

      await user.click(screen.getByRole('button', { name: 'Search' }))

      await waitFor(() => expect(screen.queryByRole('alert')).not.toBeInTheDocument())
      expect(sentSearch()).toEqual({ query: 'honey', pageNo: '1', pageSize: '12' })
    })
  })

  describe('pagination', () => {
    it('offers only a disabled first page before there are results', async () => {
      await renderSearchPage()

      expect(pageControlLabels()).toEqual(['Previous page', '1', 'Next page'])
      expect(pageControl('Previous page')).toBeDisabled()
      expect(pageControl('1')).toBeDisabled()
      expect(pageControl('Next page')).toBeDisabled()
      expect(within(pagination()).queryByRole('button', { current: 'page' })).toBeNull()
    })

    it('shows a page for each page of results, with the first one current', async () => {
      searchFinds(36)
      const user = await renderSearchPage()

      await search(user, 'honey')

      await waitFor(() =>
        expect(pageControlLabels()).toEqual(['Previous page', '1', '2', '3', 'Next page']),
      )
      expect(currentPage()).toHaveTextContent('1')
    })

    it('asks for the clicked page with the same query and options, and makes it current', async () => {
      searchFinds(36)
      const user = await renderSearchPage()
      await user.selectOptions(selectField('Sort By'), 'Time (Asc)')
      await search(user, 'honey')

      await user.click(await within(pagination()).findByRole('button', { name: '2' }))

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
      searchFinds(36)
      const user = await renderSearchPage()
      await search(user, 'honey')
      await within(pagination()).findByRole('button', { name: '3' })

      await user.click(pageControl('Next page'))
      expect(sentSearch()).toMatchObject({ query: 'honey', pageNo: '2' })
      await waitFor(() => expect(currentPage()).toHaveTextContent('2'))

      await user.click(pageControl('Previous page'))
      expect(sentSearch()).toMatchObject({ query: 'honey', pageNo: '1' })
      await waitFor(() => expect(currentPage()).toHaveTextContent('1'))
    })

    it('disables Previous on the first page and Next on the last', async () => {
      searchFinds(36)
      const user = await renderSearchPage()
      await search(user, 'honey')
      await within(pagination()).findByRole('button', { name: '3' })

      expect(pageControl('Previous page')).toBeDisabled()
      expect(pageControl('Next page')).toBeEnabled()

      await user.click(pageControl('3'))
      await waitFor(() => expect(currentPage()).toHaveTextContent('3'))
      expect(pageControl('Previous page')).toBeEnabled()
      expect(pageControl('Next page')).toBeDisabled()
    })

    it('shows the first pages of many, and the last one', async () => {
      searchFinds(240)
      const user = await renderSearchPage()

      await search(user, 'honey')

      await within(pagination()).findByRole('button', { name: '20' })
      expect(pageControlLabels()).toEqual([
        'Previous page',
        '1',
        '2',
        '3',
        '4',
        '5',
        '6',
        '7',
        '20',
        'Next page',
      ])
    })

    it('keeps two pages either side of the current one in reach, with the first and the last', async () => {
      searchFinds(240)
      const user = await renderSearchPage()
      await search(user, 'honey')

      await user.click(await within(pagination()).findByRole('button', { name: '7' }))
      await waitFor(() => expect(currentPage()).toHaveTextContent('7'))
      expect(pageControlLabels()).toEqual([
        'Previous page',
        '1',
        '5',
        '6',
        '7',
        '8',
        '9',
        '20',
        'Next page',
      ])

      await user.click(pageControl('9'))
      await waitFor(() => expect(currentPage()).toHaveTextContent('9'))
      expect(pageControlLabels()).toEqual([
        'Previous page',
        '1',
        '7',
        '8',
        '9',
        '10',
        '11',
        '20',
        'Next page',
      ])
    })

    it('offers only the pages the api can return, though the search found more', async () => {
      searchFinds(2000, 76)
      const user = await renderSearchPage()
      await search(user, 'honey')

      await user.click(await within(pagination()).findByRole('button', { name: '76' }))

      await waitFor(() => expect(currentPage()).toHaveTextContent('76'))
      expect(sentSearch()).toMatchObject({ query: 'honey', pageNo: '76' })
      expect(pageControl('Next page')).toBeDisabled()
    })

    it('shows the last pages of many when the last is current, and the first one', async () => {
      searchFinds(240)
      const user = await renderSearchPage()
      await search(user, 'honey')

      await user.click(await within(pagination()).findByRole('button', { name: '20' }))

      await waitFor(() => expect(currentPage()).toHaveTextContent('20'))
      expect(pageControlLabels()).toEqual([
        'Previous page',
        '1',
        '14',
        '15',
        '16',
        '17',
        '18',
        '19',
        '20',
        'Next page',
      ])
    })

    describe('after the form was changed', () => {
      it('asks for another page of the search that was sent, not of the form', async () => {
        searchFinds(36)
        const user = await renderSearchPage()
        await user.selectOptions(selectField('Sort By'), 'Time (Asc)')
        await search(user, 'honey')
        await within(pagination()).findByRole('button', { name: '3' })

        await user.clear(queryInput())
        await user.type(queryInput(), 'garlic')
        await user.selectOptions(selectField('Sort By'), '---')
        await user.selectOptions(selectField('Meal Type'), 'Dessert')
        await user.click(pageControl('2'))

        expect(sentSearch()).toEqual({
          query: 'honey',
          pageNo: '2',
          pageSize: '12',
          sortBy: 'time',
          sortOrder: 'asc',
        })
        await waitFor(() => expect(currentPage()).toHaveTextContent('2'))
        expect(queryInput()).toHaveValue('garlic')
      })

      it('still lets the changed form be searched once the page comes', async () => {
        searchFinds(36)
        const user = await renderSearchPage()
        await search(user, 'honey')
        await within(pagination()).findByRole('button', { name: '3' })
        await user.selectOptions(selectField('Meal Type'), 'Dessert')

        await user.click(pageControl('2'))
        await waitFor(() => expect(currentPage()).toHaveTextContent('2'))
        await user.click(screen.getByRole('button', { name: 'Search' }))

        expect(sentSearch()).toEqual({
          query: 'honey',
          pageNo: '1',
          pageSize: '12',
          mealType: 'dessert',
        })
      })
    })
  })
})
