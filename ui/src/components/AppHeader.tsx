import type { ReactNode } from 'react'
import { Link, useNavigate } from 'react-router'
import {
  ActionIcon,
  Anchor,
  Badge,
  Button,
  Group,
  Menu,
  Modal,
  Text,
  useMantineColorScheme,
  type MantineColorScheme,
} from '@mantine/core'
import { useDisclosure } from '@mantine/hooks'
import { IconCheck, IconContrast, IconLogout, IconMoon, IconSun } from '@tabler/icons-react'

import { isDemo } from 'src/demo/mode'
import { userLogout } from 'src/services/authService'

const colorSchemes: { value: MantineColorScheme; label: string; icon: ReactNode }[] = [
  { value: 'light', label: 'Light', icon: <IconSun size={18} /> },
  { value: 'dark', label: 'Dark', icon: <IconMoon size={18} /> },
  { value: 'auto', label: 'Auto', icon: <IconContrast size={18} /> },
]

const AppHeader = () => {
  const { colorScheme, setColorScheme } = useMantineColorScheme()
  const [logoutOpened, { open: openLogout, close: closeLogout }] = useDisclosure(false)
  const navigate = useNavigate()

  // Logged out here at once, so the login page opens without waiting for the gateway to answer.
  const logout = () => {
    userLogout()
    closeLogout()
    navigate('/login', { replace: true })
  }

  return (
    <>
      <Group wrap="nowrap" flex={1}>
        <Anchor component={Link} to="/recipes" visibleFrom="sm">
          Search
        </Anchor>
        {isDemo && (
          <Badge variant="light" tt="none">
            Demo
            <Text span inherit visibleFrom="sm">
              : made-up recipes, no server
            </Text>
          </Badge>
        )}
        {/* ml="auto" keeps these on the right when the Search link is hidden on phones. */}
        <Group gap="xs" wrap="nowrap" ml="auto">
          <Menu position="bottom-end">
            <Menu.Target>
              <ActionIcon variant="subtle" color="gray" size="lg" aria-label="Colour scheme">
                {colorSchemes.find((scheme) => scheme.value === colorScheme)?.icon}
              </ActionIcon>
            </Menu.Target>
            <Menu.Dropdown>
              {colorSchemes.map(({ value, label, icon }) => (
                <Menu.Item
                  key={value}
                  leftSection={icon}
                  rightSection={value === colorScheme && <IconCheck size={14} />}
                  onClick={() => setColorScheme(value)}
                >
                  {label}
                </Menu.Item>
              ))}
            </Menu.Dropdown>
          </Menu>
          <ActionIcon
            variant="subtle"
            color="gray"
            size="lg"
            aria-label="Logout"
            onClick={openLogout}
          >
            <IconLogout size={18} />
          </ActionIcon>
        </Group>
      </Group>

      <Modal opened={logoutOpened} onClose={closeLogout} title="Confirmation">
        <Text>Are you sure you want to leave?</Text>
        <Group justify="flex-end" mt="md">
          <Button variant="default" onClick={closeLogout}>
            Cancel
          </Button>
          <Button onClick={logout}>Logout</Button>
        </Group>
      </Modal>
    </>
  )
}

export default AppHeader
