import { Link, NavLink as RouterNavLink } from 'react-router'
import { AppShell, Burger, NavLink } from '@mantine/core'

import navigation from 'src/_nav'
import AppLogo from 'src/components/AppLogo'
import classes from './AppSidebar.module.css'

interface AppSidebarProps {
  // Closes the navbar on phones: after following a link, or from its close button.
  onClose: () => void
}

// React Router's NavLink marks the current page with aria-current, which Mantine's NavLink styles as active.
const AppSidebar = ({ onClose }: AppSidebarProps) => (
  <AppShell.Navbar withBorder={false} className={classes.navbar} aria-label="Main">
    <AppShell.Section className={classes.brand}>
      {/* On phones the open navbar covers the header and its burger, so it needs its own way out. */}
      <Burger
        opened
        onClick={onClose}
        hiddenFrom="sm"
        size="sm"
        color="dark.0"
        aria-label="Close navigation"
      />
      <Link to="/recipes" onClick={onClose} className={classes.logo}>
        <AppLogo />
        Hold the Onions
      </Link>
    </AppShell.Section>
    <AppShell.Section grow p="xs">
      {navigation.map((item) => (
        <NavLink
          key={item.to}
          label={item.name}
          leftSection={item.icon}
          onClick={onClose}
          className={classes.link}
          renderRoot={(props) => <RouterNavLink to={item.to} {...props} />}
        />
      ))}
    </AppShell.Section>
  </AppShell.Navbar>
)

export default AppSidebar
