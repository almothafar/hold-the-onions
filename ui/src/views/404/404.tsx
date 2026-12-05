import { Center, Group, Text, Title } from '@mantine/core'

const Page404 = () => (
  <Center mih="100dvh" p="md">
    <Group gap="lg" wrap="nowrap">
      <Title order={1} fz={72} fw={300} lh={1}>
        404
      </Title>
      <div>
        <Title order={2} size="h4">
          Oops! You&apos;re lost.
        </Title>
        <Text c="dimmed">The page you are looking for was not found.</Text>
      </div>
    </Group>
  </Center>
)

export default Page404
