import { Card, Image, Table, Title } from '@mantine/core'
import { IconCircleCheck, IconCircleX } from '@tabler/icons-react'
import PropTypes from 'prop-types'
import CalculatedCaloriesLabel from 'src/views/recipes/CalculatedCaloriesLabel'
import RecipeModel from 'src/views/recipes/RecipeModel'
import NoImageSrc from 'src/assets/recipe-no-image.png'
import cardClasses from 'src/views/recipes/RecipeCard.module.css'

// Named items in alphabetical order, then those without a name, which the api can send since excluding ingredients
// keeps them (it leaves the name out).
const compareNames = (a, b) => (a.name && b.name ? a.name.localeCompare(b.name) : !a.name - !b.name)

// A copy, so showing the details doesn't reorder the search result's own lists.
const sortedByName = (items) => [...items].sort(compareNames)

// Ingredients and nutrients alike: a name, an amount and a unit, which some don't have. A recipe without nutrition data
// has neither list.
const NutritionRows = ({ items }) =>
  items?.length ? (
    sortedByName(items).map((item, index) => (
      <Table.Tr key={index} tt="capitalize">
        <Table.Th scope="row" c={item.name ? undefined : 'dimmed'}>
          {item.name || 'Unnamed'}
        </Table.Th>
        <Table.Td colSpan={item.unit ? 1 : 2}>{item.amount}</Table.Td>
        <Table.Td>{item.unit}</Table.Td>
      </Table.Tr>
    ))
  ) : (
    <Table.Tr>
      <Table.Td c="dimmed">None listed</Table.Td>
    </Table.Tr>
  )

NutritionRows.propTypes = {
  items: PropTypes.arrayOf(
    PropTypes.shape({ name: PropTypes.string, amount: PropTypes.number, unit: PropTypes.string }),
  ),
}

const RecipeDetails = (props) => {
  const { model } = props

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
            <Table.Tr>
              <Table.Th scope="row">Calories</Table.Th>
              <Table.Td>{model.calories}</Table.Td>
              <Table.Td>kcal</Table.Td>
            </Table.Tr>
            <Table.Tr>
              <Table.Th scope="row">
                <CalculatedCaloriesLabel />
              </Table.Th>
              <Table.Td>{model.calculatedCalories}</Table.Td>
              <Table.Td>kcal</Table.Td>
            </Table.Tr>
            <Table.Tr>
              <Table.Th scope="row">Rating</Table.Th>
              <Table.Td colSpan={2}>{Math.round(model.rating)}%</Table.Td>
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
                {model.glutenFree ? (
                  <IconCircleCheck
                    size={24}
                    color="var(--mantine-color-green-filled)"
                    role="img"
                    aria-label="Yes"
                  />
                ) : (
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
      {/* Inline, not a wrapper component: Card styles only the sections that are its direct children. */}
      <Card.Section withBorder inheritPadding py="xs" className={cardClasses.cap}>
        <Title order={6} fz="md" fw={500}>
          Ingredients
        </Title>
      </Card.Section>
      <Card.Section>
        <Table horizontalSpacing="md">
          <Table.Tbody>
            <NutritionRows items={model.nutrition?.ingredients} />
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

RecipeDetails.propTypes = {
  model: RecipeModel,
}

export default RecipeDetails
