import { Button, Card, Drawer, Group, Image, Progress, Table, Title, Tooltip } from '@mantine/core'
import { useDisclosure } from '@mantine/hooks'
import { IconInfoCircle } from '@tabler/icons-react'
import RecipeDetails from 'src/views/recipes/RecipeDetails'
import RecipeModel from 'src/views/recipes/RecipeModel'
import NoImageSrc from 'src/assets/recipe-no-image.png'
import cardClasses from 'src/views/recipes/RecipeCard.module.css'

const ratingColor = (rating) => {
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

const RecipeSearchCard = (props) => {
  const [detailsOpened, { open: openDetails, close: closeDetails }] = useDisclosure(false)
  const { model } = props

  return (
    <Card withBorder padding="md">
      <Card.Section>
        <Image src={model.image} fallbackSrc={NoImageSrc} />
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
              <Table.Td colSpan={2}>{model.id}</Table.Td>
            </Table.Tr>
            <Table.Tr>
              <Table.Th scope="row">Calories</Table.Th>
              <Table.Td>{model.calories}</Table.Td>
              <Table.Td>kcal</Table.Td>
            </Table.Tr>
            <Table.Tr>
              <Table.Th scope="row">
                <Group gap={4} wrap="nowrap">
                  Calculated
                  <Tooltip
                    label="Calculated Calories: per assigmnent should show calories summing calories from ingredients"
                    multiline
                    w={240}
                    withArrow
                  >
                    <IconInfoCircle size={16} color="var(--mantine-color-blue-filled)" />
                  </Tooltip>
                </Group>
              </Table.Th>
              <Table.Td>{model.calculatedCalories}</Table.Td>
              <Table.Td>kcal</Table.Td>
            </Table.Tr>
            <Table.Tr>
              <Table.Th scope="row">Rating</Table.Th>
              <Table.Td colSpan={2}>
                {model.rating > 5 ? (
                  <Progress.Root size="xl">
                    <Progress.Section value={model.rating} color={ratingColor(model.rating)}>
                      <Progress.Label>{Math.round(model.rating)}%</Progress.Label>
                    </Progress.Section>
                  </Progress.Root>
                ) : (
                  '---'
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
      <Drawer opened={detailsOpened} onClose={closeDetails} title="Recipe Details" position="left">
        <RecipeDetails model={model} />
      </Drawer>
    </Card>
  )
}

RecipeSearchCard.propTypes = {
  model: RecipeModel,
}

export default RecipeSearchCard
