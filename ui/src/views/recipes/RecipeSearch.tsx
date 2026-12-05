import { useEffect, useRef, useState, type ChangeEvent, type SubmitEvent } from 'react'
import {
  Alert,
  Button,
  Card,
  Fieldset,
  Flex,
  Grid,
  Group,
  LoadingOverlay,
  NativeSelect,
  SimpleGrid,
  Text,
  TextInput,
  Title,
} from '@mantine/core'
import { IconAlertTriangle, IconChevronDown } from '@tabler/icons-react'
import { RequireAuth } from 'src/components'
import { searchRecipe } from 'src/services/apiService'
import RecipeSearchCard from 'src/views/recipes/RecipeSearchCard'
import RecipePagination from 'src/views/recipes/RecipePagination'
import { failureMessage, type FailureWords } from 'src/services/failureMessage'
import type { PaginatedResponse, Recipe, SearchOptions } from 'src/services/types'
import cardClasses from 'src/views/recipes/RecipeCard.module.css'

const sortOptions = [
  { value: '', label: '---' },
  { value: 'calories:asc', label: 'Calories (Asc)' },
  { value: 'calories:desc', label: 'Calories (Desc)' },
  { value: 'healthiness:asc', label: 'Healthiness (Asc)' },
  { value: 'healthiness:desc', label: 'Healthiness (Desc)' },
  { value: 'time:asc', label: 'Time (Asc)' },
  { value: 'time:desc', label: 'Time (Desc)' },
]
const minCaloriesOptions = [{ value: '', label: '0' }, '50', '100', '150']
const maxCaloriesOptions = [{ value: '', label: 'Unlimited' }, '200', '300', '400', '500', '600']
const mealTypeOptions = [
  { value: '', label: 'N/A' },
  { value: 'main course', label: 'Main Course' },
  { value: 'dessert', label: 'Dessert' },
  { value: 'drink', label: 'Drink' },
  { value: 'breakfast', label: 'Breakfast' },
  { value: 'side dish', label: 'Side dish' },
]

// The unit, next to the chevron NativeSelect would otherwise show alone.
const kcalSection = (
  <Group gap={4} wrap="nowrap">
    <Text size="sm" c="dimmed">
      kcal
    </Text>
    <IconChevronDown size={14} />
  </Group>
)

// What a failed search says.
const searchFailures: FailureWords = {
  quotaUsedUp:
    'The daily quota for recipe searches is used up. Searching works again after it resets at midnight UTC.',
  tooMany: (retryTime) => `Too many searches for now. Searching works again ${retryTime}.`,
  otherwise: 'The recipes could not be loaded. Please try again.',
}

// A search as the form sends it, without the page.
interface Search {
  query: string
  options: SearchOptions
}

// Whether two searches ask for the same recipes: spaces around the query don't make another search.
const sameSearch = (a: Search, b: Search | null) => {
  if (!b || a.query.trim() !== b.query.trim()) {
    return false
  }
  // The options hold only the ones chosen, under SearchOptions' names.
  const names = Object.keys(a.options) as (keyof SearchOptions)[]
  return (
    names.length === Object.keys(b.options).length &&
    names.every((name) => a.options[name] === b.options[name])
  )
}

const RecipeList = () => {
  const [query, setQuery] = useState('')
  const [sortBy, setSortBy] = useState('')
  const [minCalories, setMinCalories] = useState('')
  const [maxCalories, setMaxCalories] = useState('')
  const [mealType, setMealType] = useState('')

  // The search the results come from, as it was sent. The pages ask for more of it, whatever the form holds by then.
  const [lastSearch, setLastSearch] = useState<Search | null>(null)
  const [rowsData, setRowsData] = useState<PaginatedResponse<Recipe>>({
    result: [],
    total: 0,
    pageSize: 12,
    pageNo: 1,
    lastPageNo: 1,
  })
  const [searching, setSearching] = useState(false)
  // The last search's failure, as the message the page shows; null while nothing failed.
  const [failure, setFailure] = useState<string | null>(null)

  const form = useRef<HTMLFormElement>(null)
  const pager = useRef<HTMLElement>(null)
  const resultsHeading = useRef<HTMLParagraphElement>(null)
  const focusBeforeSearch = useRef<HTMLElement>(null)

  // The form and the pager are disabled while a search is on its way, and the browser takes focus off the control you
  // used. Once the answer is in, focus goes back to it. A page number's button can be showing another number by then,
  // since the window of pages moves, so the current page takes its place. A control that stays disabled, such as Search
  // after a search, hands focus to the results' heading instead.
  useEffect(() => {
    const control = focusBeforeSearch.current
    if (searching || !control) {
      return
    }
    focusBeforeSearch.current = null
    const fromPager = pager.current?.contains(control)
    if (!fromPager && !form.current?.contains(control)) {
      return
    }
    // Previous and Next are the pager's only labelled buttons; the page numbers are named by their text.
    const target =
      fromPager && !control.hasAttribute('aria-label')
        ? pager.current?.querySelector<HTMLElement>('[aria-current="page"]')
        : control
    if (target && !('disabled' in target && target.disabled)) {
      target.focus()
    } else {
      resultsHeading.current?.focus()
    }
  }, [searching])

  const previousQuery = lastSearch ? lastSearch.query.trim() : ''
  // Spaces don't count: a query of only spaces would have Spoonacular answer with every recipe it has.
  const validQuery = () => query.replace(/\s/g, '').length >= 3

  const reset = () => {
    setQuery('')
    setSortBy('')
    setMinCalories('')
    setMaxCalories('')
    setMealType('')
  }

  // The search the form holds now, without the page.
  const formSearch = () => {
    const options: SearchOptions = {}

    if (sortBy) {
      const [field, order] = sortBy.split(':')
      options.sortBy = field
      options.sortOrder = order === 'desc' ? 'desc' : 'asc'
    }

    if (mealType) {
      options.mealType = mealType
    }

    if (minCalories) {
      options.minCalories = minCalories
    }

    if (maxCalories) {
      options.maxCalories = maxCalories
    }

    return { query, options }
  }

  // Asks for one page of the search.
  const searchForRecipe = async (search: Search, pageNo: number) => {
    const active = document.activeElement
    focusBeforeSearch.current = active instanceof HTMLElement ? active : null
    setSearching(true)
    setFailure(null)
    try {
      const response = await searchRecipe(search.query, {
        ...search.options,
        pageSize: rowsData.pageSize,
        pageNo,
      })
      setRowsData(response)
      setLastSearch(search)
    } catch (error) {
      // The results stay those of the last search that worked, and the form stays as it was, so it can be sent again.
      setFailure(failureMessage(error, searchFailures))
    } finally {
      setSearching(false)
    }
  }

  const submit = (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault()
    searchForRecipe(formSearch(), 1)
  }

  // Another page of the search the results come from, which the pages need before they offer one. The form keeps
  // whatever was changed in it, still to be sent.
  const changePage = (pageNo: number) => {
    if (lastSearch) {
      searchForRecipe(lastSearch, pageNo)
    }
  }

  // The api leaves the results out when Spoonacular sends none.
  const results = rowsData.result ?? []
  const havingResult = () => results.length > 0

  // Search asks for what the form holds, unless that is the search the results already come from. Comparing with it,
  // rather than tracking changes, lets Clear count and an option changed back not.
  const isValidForm = () => validQuery() && !sameSearch(formSearch(), lastSearch)

  const selectChange =
    (setValue: (value: string) => void) => (event: ChangeEvent<HTMLSelectElement>) =>
      setValue(event.currentTarget.value)

  return (
    <RequireAuth>
      {/* The card is the form, so its sections stay its direct children, as Card.Section needs. */}
      <Card ref={form} withBorder mb="lg" component="form" onSubmit={submit}>
        <Card.Section withBorder inheritPadding py="sm" className={cardClasses.cap}>
          <Text fw={700}>Recipe Search</Text>
        </Card.Section>
        <Text c="dimmed" my="md">
          Please define query for recipe that you want to search for, can contains a name of recipe
          or ingredient
        </Text>
        {/* Disables every field and button at once while a search is on its way. Mantine's unstyled fieldset keeps the
            browser's own side margin, hence m={0}. */}
        <Fieldset variant="unstyled" m={0} disabled={searching}>
          <Grid>
            <Grid.Col span={{ base: 12, sm: 8 }}>
              <TextInput
                label="Query"
                value={query}
                onChange={(event) => setQuery(event.currentTarget.value)}
                placeholder="Try search for (Honey)"
                minLength={3}
                required
              />
            </Grid.Col>
            <Grid.Col span={{ base: 12, sm: 4 }}>
              <NativeSelect
                label="Sort By"
                data={sortOptions}
                value={sortBy}
                onChange={selectChange(setSortBy)}
              />
            </Grid.Col>
            <Grid.Col span={{ base: 12, sm: 6, lg: 4 }}>
              <NativeSelect
                label="Min Calories"
                data={minCaloriesOptions}
                value={minCalories}
                onChange={selectChange(setMinCalories)}
                rightSection={kcalSection}
                rightSectionWidth={56}
                rightSectionPointerEvents="none"
              />
            </Grid.Col>
            <Grid.Col span={{ base: 12, sm: 6, lg: 4 }}>
              <NativeSelect
                label="Max Calories"
                data={maxCaloriesOptions}
                value={maxCalories}
                onChange={selectChange(setMaxCalories)}
                rightSection={kcalSection}
                rightSectionWidth={56}
                rightSectionPointerEvents="none"
              />
            </Grid.Col>
            <Grid.Col span={{ base: 12, sm: 6, lg: 4 }}>
              <NativeSelect
                label="Meal Type"
                data={mealTypeOptions}
                value={mealType}
                onChange={selectChange(setMealType)}
              />
            </Grid.Col>
          </Grid>
          <Flex direction={{ base: 'column', sm: 'row' }} justify="flex-end" gap="xs" mt="md">
            <Button variant="default" onClick={reset}>
              Clear
            </Button>
            <Button type="submit" disabled={!isValidForm()}>
              Search
            </Button>
          </Flex>
        </Fieldset>
      </Card>

      <Card withBorder>
        <Card.Section withBorder inheritPadding py="sm" className={cardClasses.cap}>
          {/* Focusable from code only, for when the control a search came from stays disabled. */}
          <Text ref={resultsHeading} tabIndex={-1} display="inline-block">
            Result
          </Text>
        </Card.Section>
        <Card.Section inheritPadding py="md" pos="relative" aria-busy={searching}>
          {/* Below the header (z-index 100), which Mantine's default of 400 would cover on a scrolled page. */}
          <LoadingOverlay visible={searching} zIndex={1} />
          {failure && (
            <Alert color="red" icon={<IconAlertTriangle />} title="Search failed" mb="md">
              {failure}
            </Alert>
          )}
          {havingResult() ? (
            // As many columns as fit, each as wide as a card's table needs with four-digit calories ("1234.56 kcal"),
            // so neither the sidebar nor a narrow window squeezes a card. Breakpoints on the window couldn't see the sidebar.
            <SimpleGrid minColWidth="15rem">
              {results.map((row) => (
                <RecipeSearchCard key={row.id} model={row} />
              ))}
            </SimpleGrid>
          ) : (
            <Card withBorder w={{ base: '100%', sm: '50%' }} mx="auto">
              <Title order={6}>
                {previousQuery
                  ? `No Result found for query "${previousQuery}"`
                  : 'Search is not started yet'}
              </Title>
              <Card.Section withBorder inheritPadding py="xs" mt="md" className={cardClasses.cap}>
                <Text size="sm" c="dimmed">
                  {previousQuery
                    ? 'Please try to change your query'
                    : 'Start your search to see result'}
                </Text>
              </Card.Section>
            </Card>
          )}
        </Card.Section>
        <RecipePagination
          ref={pager}
          currentPage={rowsData.pageNo}
          lastPageNo={rowsData.lastPageNo}
          hasResult={havingResult()}
          disabled={searching}
          onChange={changePage}
        />
      </Card>
    </RequireAuth>
  )
}

export default RecipeList
