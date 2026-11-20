import { AppShell, Burger, Group } from '@mantine/core'
import { useDisclosure } from '@mantine/hooks'

import { AppContent, AppFooter, AppHeader, AppSidebar } from 'src/components'

const DefaultLayout = () => {
  // The navbar starts closed on phones, where it covers the page, and open on wider screens.
  const [mobileNavbarOpened, { toggle: toggleMobileNavbar, close: closeMobileNavbar }] =
    useDisclosure(false)
  const [desktopNavbarOpened, { toggle: toggleDesktopNavbar }] = useDisclosure(true)

  // The "alt" layout runs the navbar the full height of the page, with the header and footer beside it.
  return (
    <AppShell
      layout="alt"
      header={{ height: 60 }}
      navbar={{
        width: 256,
        breakpoint: 'sm',
        collapsed: { mobile: !mobileNavbarOpened, desktop: !desktopNavbarOpened },
      }}
      footer={{ height: 40 }}
      padding="md"
    >
      <AppShell.Header>
        <Group h="100%" px="md" wrap="nowrap">
          <Burger
            opened={mobileNavbarOpened}
            onClick={toggleMobileNavbar}
            hiddenFrom="sm"
            size="sm"
            aria-label="Toggle navigation"
          />
          <Burger
            opened={desktopNavbarOpened}
            onClick={toggleDesktopNavbar}
            visibleFrom="sm"
            size="sm"
            aria-label="Toggle navigation"
          />
          <AppHeader />
        </Group>
      </AppShell.Header>
      <AppSidebar onClose={closeMobileNavbar} />
      <AppShell.Main>
        <AppContent />
      </AppShell.Main>
      <AppShell.Footer>
        <AppFooter />
      </AppShell.Footer>
    </AppShell>
  )
}

export default DefaultLayout
