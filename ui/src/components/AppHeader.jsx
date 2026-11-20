import { Link, useNavigate } from 'react-router'
import {
  ActionIcon,
  Anchor,
  Button,
  Group,
  Menu,
  Modal,
  Text,
  useMantineColorScheme,
} from '@mantine/core'
import { useDisclosure } from '@mantine/hooks'
import { IconCheck, IconContrast, IconLogout, IconMoon, IconSun } from '@tabler/icons-react'

import { userLogout } from 'src/services/authService'

const colorSchemes = [
  { value: 'light', label: 'Light', icon: <IconSun size={18} /> },
  { value: 'dark', label: 'Dark', icon: <IconMoon size={18} /> },
  { value: 'auto', label: 'Auto', icon: <IconContrast size={18} /> },
]

const AppHeader = () => {
  const { colorScheme, setColorScheme } = useMantineColorScheme()
  const [logoutOpened, { open: openLogout, close: closeLogout }] = useDisclosure(false)
  const navigate = useNavigate()

  const logout = async () => {
    await userLogout()
    closeLogout()
    navigate('/login', { replace: true })
  }

  return (
    <>
      <Group justify="space-between" wrap="nowrap" flex={1}>
        <Group wrap="nowrap">
          <Anchor component={Link} to="/recipes" c="inherit" fw={700} underline="never">
            YUM Controller
          </Anchor>
          <Anchor component={Link} to="/recipes" visibleFrom="sm">
            Search
          </Anchor>
        </Group>
        <Group gap="xs" wrap="nowrap">
          <Menu position="bottom-end">
            <Menu.Target>
              <ActionIcon variant="subtle" color="gray" size="lg" aria-label="Colour scheme">
                {colorSchemes.find((scheme) => scheme.value === colorScheme).icon}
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
