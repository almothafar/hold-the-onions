import { useState } from 'react'
import {
  Alert,
  Anchor,
  Button,
  Card,
  Checkbox,
  Group,
  Image,
  Table,
  Text,
  Title,
} from '@mantine/core'
import { IconAlertTriangle, IconCircleCheck, IconCircleX } from '@tabler/icons-react'
import { fetchRecipeDetails } from 'src/services/apiService'
import CalculatedCaloriesLabel from 'src/views/recipes/CalculatedCaloriesLabel'
import { failureMessage, type FailureWords } from 'src/services/failureMessage'
import type { Nutrient, Recipe } from 'src/services/types'
import NoImageSrc from 'src/assets/recipe-no-image.png'
import cardClasses from 'src/views/recipes/RecipeCard.module.css'

// Named items in alphabetical order, then those without a name, which the api can send since excluding ingredients
// keeps them (it leaves the name out).
const compareNames = (a: Nutrient, b: Nutrient) =>
  a.name && b.name ? a.name.localeCompare(b.name) : Number(!a.name) - Number(!b.name)

// A copy, so showing the details doesn't reorder the search result's own lists.
const sortedByName = (items: Nutrient[]) => [...items].sort(compareNames)

// The api matches excluded ingredients by name, ignoring case, so ingredients that share a name are excluded together.
// toLowerCase, unlike toLocaleLowerCase, lowers case the same way in every language, as the api does.
const nameKey = (name: string) => name.toLowerCase()

// A URL as a web page's, or undefined for anything else: the URL comes from Spoonacular, and a link to a javascript: or
// data: URL would run or show something other than a page.
const webPage = (url?: string) => {
  if (!url) return undefined
  try {
    const page = new URL(url)
    return page.protocol === 'https:' || page.protocol === 'http:' ? page : undefined
  } catch {
    return undefined
  }
}

// Where the recipe comes from, credited as Spoonacular's terms ask: the website's name, linked to the recipe's page
// there. Without a name, the page's host names the website; with neither, there is nothing to credit.
const sourceOf = ({ sourceName, sourceUrl }: Recipe) => {
  const page = webPage(sourceUrl)
  const name = sourceName?.trim() || page?.hostname
  return name ? { name, page: page?.href } : undefined
}

// What a failed recalculation says.
const recalculationFailures: FailureWords = {
  quotaUsedUp:
    "Spoonacular's daily quota is used up. Recalculating works again after it resets at midnight UTC.",
  tooMany: (retryTime) =>
    `Too many recipe requests for now. Recalculating works again ${retryTime}.`,
  otherwise: 'Calculated calories could not be updated. Please try again.',
}

interface NutritionRowsProps {
  items?: Nutrient[]
  excluded?: Set<string>
  onToggle?: (name: string) => void
}

// Ingredients and nutrients alike: a name, an amount and a unit, which some don't have. A recipe without nutrition data
// has neither list. Given onToggle, each name is a checkbox that excludes the ingredient, struck through while it is
// excluded; an ingredient without a name can't be.
const NutritionRows = ({ items, excluded, onToggle }: NutritionRowsProps) =>
  items?.length ? (
    sortedByName(items).map((item, index) => {
      const name = item.name || 'Unnamed'
      const isExcluded = Boolean(item.name && excluded?.has(nameKey(item.name)))
      return (
        <Table.Tr key={index} tt="capitalize" td={isExcluded ? 'line-through' : undefined}>
          <Table.Th scope="row" c={item.name && !isExcluded ? undefined : 'dimmed'}>
            {onToggle ? (
              <Checkbox
                label={name}
                aria-label={item.name ? `Exclude ${item.name}` : undefined}
                checked={isExcluded}
                disabled={!item.name}
                onChange={() => item.name && onToggle(item.name)}
              />
            ) : (
              name
            )}
          </Table.Th>
          {/* Without a unit, the amount takes the unit's column too, so every row has three. */}
          <Table.Td colSpan={item.unit ? 1 : 2}>{item.amount ?? '-'}</Table.Td>
          {item.unit ? <Table.Td>{item.unit}</Table.Td> : null}
        </Table.Tr>
      )
    })
  ) : (
    <Table.Tr>
      <Table.Td c="dimmed">None listed</Table.Td>
    </Table.Tr>
  )

const RecipeDetails = ({ model }: { model: Recipe }) => {
  const ingredients = model.nutrition?.ingredients
  const source = sourceOf(model)

  // The ticked names, as nameKey gives them. Ticking calls nothing: Recalculate does, once for what is ticked by then.
  const [excluded, setExcluded] = useState(() => new Set<string>())
  // The calculated calories the api gave for each set of excluded names, so going back to one asks for nothing;
  // undefined where it couldn't add them up.
  const [recalculated, setRecalculated] = useState(() => new Map<string, number | undefined>())
  const [recalculating, setRecalculating] = useState(false)
  // The last recalculation's failure, as the message the panel shows; null while nothing failed.
  const [failure, setFailure] = useState<string | null>(null)

  const hasIngredients = Boolean(ingredients?.length)
  const excludedNames = [...excluded].sort()
  // The ticked names as one string, the key of their answer in recalculated.
  const exclusionKey = excludedNames.join('\n')
  // With nothing excluded, the search result's own value is the answer.
  const nothingExcluded = excluded.size === 0
  const calculatedCaloriesKnown = nothingExcluded || recalculated.has(exclusionKey)
  const calculatedCalories = nothingExcluded
    ? model.calculatedCalories
    : recalculated.get(exclusionKey)

  // Another tick leaves the last failure behind: it was about other ticks, and its time to wait runs on.
  const toggle = (name: string) => {
    setFailure(null)
    setExcluded((previous) => {
      const next = new Set(previous)
      if (!next.delete(nameKey(name))) {
        next.add(nameKey(name))
      }
      return next
    })
  }

  // The answer belongs to the names it was asked for, whatever is ticked by the time it comes.
  const recalculate = async () => {
    setRecalculating(true)
    setFailure(null)
    try {
      const details = await fetchRecipeDetails(model.id, excludedNames)
      setRecalculated((previous) => new Map(previous).set(exclusionKey, details.calculatedCalories))
    } catch (error) {
      setFailure(failureMessage(error, recalculationFailures))
    } finally {
      setRecalculating(false)
    }
  }

  return (
    <Card withBorder padding="md">
      <Card.Section>
        {/* alt="": the title just below names the recipe, and an alt would have screen readers say it twice. */}
        <Image src={model.image} fallbackSrc={NoImageSrc} alt="" />
      </Card.Section>
      <Title order={5} fz="xl" fw={500} lh={1.2} my="md">
        {model.title}
      </Title>
      <Card.Section>
        <Table horizontalSpacing="md">
          <Table.Tbody>
            <Table.Tr>
              <Table.Th scope="row">ID</Table.Th>
              <Table.Td colSpan={2}>{model.id}</Table.Td>
            </Table.Tr>
            {source && (
              <Table.Tr>
                <Table.Th scope="row">Source</Table.Th>
                <Table.Td colSpan={2}>
                  {source.page ? (
                    <Anchor href={source.page} target="_blank" rel="noreferrer">
                      {source.name}
                    </Anchor>
                  ) : (
                    source.name
                  )}
                </Table.Td>
              </Table.Tr>
            )}
            <Table.Tr>
              <Table.Th scope="row">Calories</Table.Th>
              <Table.Td>{model.calories ?? '-'}</Table.Td>
              <Table.Td>kcal</Table.Td>
            </Table.Tr>
            {/* Polite, so a screen reader says the new value once it comes, or that it waits for Recalculate. */}
            <Table.Tr aria-live="polite">
              <Table.Th scope="row">
                <CalculatedCaloriesLabel />
              </Table.Th>
              {calculatedCaloriesKnown ? (
                <>
                  {/* - for unknown, as the cards show it: the api can't add up calories an ingredient lacks. */}
                  <Table.Td>{calculatedCalories ?? '-'}</Table.Td>
                  <Table.Td>kcal</Table.Td>
                </>
              ) : (
                <Table.Td colSpan={2} c="dimmed">
                  Press Recalculate
                </Table.Td>
              )}
            </Table.Tr>
            <Table.Tr>
              <Table.Th scope="row">Rating</Table.Th>
              <Table.Td colSpan={2}>
                {model.rating === undefined ? '-' : `${Math.round(model.rating)}%`}
              </Table.Td>
            </Table.Tr>
            <Table.Tr>
              <Table.Th scope="row">Preparation Time</Table.Th>
              <Table.Td>{model.preparationMinutes ?? '-'}</Table.Td>
              <Table.Td>Minutes</Table.Td>
            </Table.Tr>
            <Table.Tr>
              <Table.Th scope="row">Cooking Time</Table.Th>
              <Table.Td>{model.cookingMinutes ?? '-'}</Table.Td>
              <Table.Td>Minutes</Table.Td>
            </Table.Tr>
            <Table.Tr>
              <Table.Th scope="row">Ready In</Table.Th>
              <Table.Td>{model.readyInMinutes ?? '-'}</Table.Td>
              <Table.Td>Minutes</Table.Td>
            </Table.Tr>
            <Table.Tr>
              <Table.Th scope="row">Gluten Free</Table.Th>
              <Table.Td colSpan={2}>
                {/* - where the api doesn't say: no answer isn't a No. */}
                {model.glutenFree === undefined && '-'}
                {model.glutenFree === true && (
                  <IconCircleCheck
                    size={24}
                    color="var(--mantine-color-green-filled)"
                    role="img"
                    aria-label="Yes"
                  />
                )}
                {model.glutenFree === false && (
                  <IconCircleX
                    size={24}
                    color="var(--mantine-color-red-filled)"
                    role="img"
                    aria-label="No"
                  />
                )}
              </Table.Td>
            </Table.Tr>
          </Table.Tbody>
        </Table>
      </Card.Section>
      {/* The disclaimer Spoonacular's terms ask for, next to the figures it is about. */}
      <Card.Section inheritPadding py="xs">
        <Text size="sm" c="dimmed">
          Calories, calculated calories, nutrients and gluten-free come from the recipe&apos;s data
          and can be wrong: don&apos;t rely on them for an allergy or a diet.
        </Text>
      </Card.Section>
      {/* Inline, not a wrapper component: Card styles only the sections that are its direct children. */}
      <Card.Section withBorder inheritPadding py="xs" className={cardClasses.cap}>
        <Group justify="space-between" wrap="nowrap">
          <Title order={6} fz="md" fw={500}>
            Ingredients
          </Title>
          {hasIngredients && (
            <Button
              size="compact-sm"
              disabled={calculatedCaloriesKnown}
              loading={recalculating}
              onClick={recalculate}
            >
              Recalculate
            </Button>
          )}
        </Group>
      </Card.Section>
      {hasIngredients && (
        <Card.Section inheritPadding pt="xs">
          <Text size="sm" c="dimmed">
            Tick ingredients to leave them out of calculated calories, then press Recalculate.
          </Text>
          {failure && (
            <Alert color="red" icon={<IconAlertTriangle />} title="Recalculation failed" mt="xs">
              {failure}
            </Alert>
          )}
        </Card.Section>
      )}
      <Card.Section>
        <Table horizontalSpacing="md">
          <Table.Tbody>
            <NutritionRows items={ingredients} excluded={excluded} onToggle={toggle} />
          </Table.Tbody>
        </Table>
      </Card.Section>
      <Card.Section withBorder inheritPadding py="xs" className={cardClasses.cap}>
        <Title order={6} fz="md" fw={500}>
          Nutrient
        </Title>
      </Card.Section>
      <Card.Section>
        <Table horizontalSpacing="md">
          <Table.Tbody>
            <NutritionRows items={model.nutrition?.nutrients} />
          </Table.Tbody>
        </Table>
      </Card.Section>
    </Card>
  )
}

export default RecipeDetails
