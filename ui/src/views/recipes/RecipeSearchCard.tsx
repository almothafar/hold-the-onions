import { Button, Card, Drawer, Image, Progress, Table, Title } from '@mantine/core'
import { useDisclosure } from '@mantine/hooks'
import CalculatedCaloriesLabel from 'src/views/recipes/CalculatedCaloriesLabel'
import RecipeDetails from 'src/views/recipes/RecipeDetails'
import type { Recipe } from 'src/services/types'
import NoImageSrc from 'src/assets/recipe-no-image.png'
import cardClasses from 'src/views/recipes/RecipeCard.module.css'

const ratingColor = (rating: number) => {
  if (rating <= 25) {
    return 'red'
  } else if (rating <= 50) {
    return 'yellow'
  } else if (rating <= 75) {
    return 'blue'
  } else {
    return 'green'
  }
}

const RecipeSearchCard = ({ model }: { model: Recipe }) => {
  const [detailsOpened, { open: openDetails, close: closeDetails }] = useDisclosure(false)

  return (
    <Card withBorder padding="md">
      <Card.Section>
        {/* alt="": the title just below names the recipe, and an alt would have screen readers say it twice. */}
        <Image src={model.image} fallbackSrc={NoImageSrc} alt="" />
      </Card.Section>
      {/* Two lines high however long the title, so the cards in a row line up; sized as CoreUI's card titles were. */}
      <Title order={6} fz="md" fw={500} lh={1.2} lineClamp={2} h="2lh" my="md">
        {model.title}
      </Title>
      <Card.Section>
        <Table horizontalSpacing="md">
          <Table.Tbody>
            <Table.Tr>
              <Table.Th scope="row">ID</Table.Th>
              <Table.Td>{model.id}</Table.Td>
            </Table.Tr>
            {/* The value and its unit share a cell and never wrap apart, so a card needs one cell's padding less. */}
            <Table.Tr>
              <Table.Th scope="row">Calories</Table.Th>
              <Table.Td className={cardClasses.amount}>{model.calories ?? '-'} kcal</Table.Td>
            </Table.Tr>
            <Table.Tr>
              <Table.Th scope="row">
                <CalculatedCaloriesLabel />
              </Table.Th>
              <Table.Td className={cardClasses.amount}>
                {model.calculatedCalories ?? '-'} kcal
              </Table.Td>
            </Table.Tr>
            <Table.Tr>
              <Table.Th scope="row">Rating</Table.Th>
              <Table.Td>
                {/* A bar of 5% or less is too short to hold its label, so a rating that low is given as text. */}
                {model.rating === undefined ? (
                  '-'
                ) : model.rating > 5 ? (
                  <Progress.Root size="xl">
                    <Progress.Section
                      value={model.rating}
                      color={ratingColor(model.rating)}
                      aria-label="Rating"
                    >
                      <Progress.Label>{Math.round(model.rating)}%</Progress.Label>
                    </Progress.Section>
                  </Progress.Root>
                ) : (
                  `${Math.round(model.rating)}%`
                )}
              </Table.Td>
            </Table.Tr>
          </Table.Tbody>
        </Table>
      </Card.Section>
      <Card.Section withBorder className={cardClasses.cap}>
        <Button variant="subtle" fullWidth radius={0} onClick={openDetails}>
          Recipe Details
        </Button>
      </Card.Section>
      <Drawer
        opened={detailsOpened}
        onClose={closeDetails}
        title="Recipe Details"
        position="left"
        closeButtonProps={{ 'aria-label': 'Close' }}
      >
        <RecipeDetails model={model} />
      </Drawer>
    </Card>
  )
}

export default RecipeSearchCard
