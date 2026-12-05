import { Center, Group, Text, Title } from '@mantine/core'
import DemoNotice from 'src/demo/DemoNotice'
import { isDemo } from 'src/demo/mode'

// No footer here, so the demo build says it is one under the message.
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
        {isDemo && <DemoNotice />}
      </div>
    </Group>
  </Center>
)

export default Page404
