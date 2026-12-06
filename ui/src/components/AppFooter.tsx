import { Group, Text } from '@mantine/core'
import SpoonacularLink from 'src/components/SpoonacularLink'
import DemoNotice from 'src/demo/DemoNotice'
import { isDemo } from 'src/demo/mode'

const year = new Date().getFullYear()

// On every page after the login page: where the recipes come from, or in the demo build that it is one; the copyright
// then shows only where both fit.
const AppFooter = () => (
  <Group h="100%" px="md" justify="space-between" wrap="nowrap">
    {isDemo ? (
      <DemoNotice />
    ) : (
      <Text size="xs">
        Recipes from <SpoonacularLink inherit />
      </Text>
    )}
    <Text size="sm" c="dimmed" visibleFrom={isDemo ? 'md' : 'xs'}>
      &copy; {year} Al-Mothafar Al-Hasan
    </Text>
  </Group>
)

export default AppFooter
