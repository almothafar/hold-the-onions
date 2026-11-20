import { useState } from 'react'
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

const RecipeList = () => {
  const [query, setQuery] = useState('')
  const [sortBy, setSortBy] = useState('')
  const [minCalories, setMinCalories] = useState('')
  const [maxCalories, setMaxCalories] = useState('')
  const [mealType, setMealType] = useState('')
  const [dirtyForm, setDirtyForm] = useState(false)

  const [previousQuery, setPreviousQuery] = useState('')
  const [rowsData, setRowsData] = useState({ result: [], total: 0, pageSize: 12, pageNo: 1 })
  const [searching, setSearching] = useState(false)
  const [failed, setFailed] = useState(false)

  const validQuery = () => !!query && query.length >= 3
  const sameQuery = () => query.trim() === previousQuery

  const reset = () => {
    setQuery('')
    setSortBy('')
    setMinCalories('')
    setMaxCalories('')
    setMealType('')
  }

  const makeDirty = () => setDirtyForm(true)

  // Every search, and every page of one, is built from the form as it is now.
  const searchForRecipe = async (pageNo) => {
    const opts = {
      pageSize: rowsData.pageSize,
      pageNo,
    }

    if (sortBy) {
      const values = sortBy.split(':')
      opts.sortBy = values[0]
      opts.sortOrder = values[1]
    }

    if (mealType) {
      opts.mealType = mealType
    }

    if (minCalories) {
      opts.minCalories = minCalories
    }

    if (maxCalories) {
      opts.maxCalories = maxCalories
    }

    setSearching(true)
    setFailed(false)
    try {
      const response = await searchRecipe(query, opts)
      setRowsData(response)
      setPreviousQuery(query.trim())
      setDirtyForm(false)
    } catch {
      // The results stay those of the last search that worked, and the form stays as it was, so it can be sent again.
      setFailed(true)
    } finally {
      setSearching(false)
    }
  }

  const submit = (event) => {
    event.preventDefault()
    searchForRecipe(1)
  }

  const havingResult = () => rowsData?.result?.length > 0

  const isValidForm = () => {
    return validQuery() && (dirtyForm || !sameQuery())
  }

  const selectChange = (setValue) => (event) => {
    setValue(event.currentTarget.value)
    makeDirty()
  }

  return (
    <RequireAuth>
      {/* The card is the form, so its sections stay its direct children, as Card.Section needs. */}
      <Card withBorder mb="lg" component="form" onSubmit={submit}>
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
          <Text>Result</Text>
        </Card.Section>
        <Card.Section inheritPadding py="md" pos="relative" aria-busy={searching}>
          {/* Below the header (z-index 100), which Mantine's default of 400 would cover on a scrolled page. */}
          <LoadingOverlay visible={searching} zIndex={1} />
          {failed && (
            <Alert color="red" icon={<IconAlertTriangle />} title="Search failed" mb="md">
              The recipes could not be loaded. Please try again.
            </Alert>
          )}
          {havingResult() ? (
            <SimpleGrid cols={{ base: 1, sm: 4 }}>
              {rowsData.result.map((row) => (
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
          currentPage={rowsData.pageNo}
          pageSize={rowsData.pageSize}
          total={rowsData.total}
          hasResult={havingResult()}
          disabled={searching}
          visiblePagination={10}
          onChange={searchForRecipe}
        />
      </Card>
    </RequireAuth>
  )
}

export default RecipeList
