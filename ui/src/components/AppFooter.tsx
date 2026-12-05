import { Group, Text } from '@mantine/core'
import DemoNotice from 'src/demo/DemoNotice'
import { isDemo } from 'src/demo/mode'

const year = new Date().getFullYear()

// The demo build says it is one here, on every page; the copyright then shows only where both fit.
const AppFooter = () => (
  <Group h="100%" px="md" justify={isDemo ? 'space-between' : 'flex-end'} wrap="nowrap">
    {isDemo && <DemoNotice />}
    <Text size="sm" c="dimmed" visibleFrom={isDemo ? 'md' : undefined}>
      &copy; {year} Al-Mothafar Al-Hasan
    </Text>
  </Group>
)

export default AppFooter
