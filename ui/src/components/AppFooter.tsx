import { Group, Text } from '@mantine/core'

const year = new Date().getFullYear()

const AppFooter = () => (
  <Group h="100%" px="md" justify="flex-end">
    <Text size="sm" c="dimmed">
      &copy; {year} Al-Mothafar Al-Hasan
    </Text>
  </Group>
)

export default AppFooter
