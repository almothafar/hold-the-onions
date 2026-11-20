import { NavLink as RouterNavLink } from 'react-router'
import { AppShell, NavLink } from '@mantine/core'
import PropTypes from 'prop-types'

import navigation from 'src/_nav'
import classes from './AppSidebar.module.css'

// React Router's NavLink marks the current page with aria-current, which Mantine's NavLink styles as active.
const AppSidebar = ({ onNavigate }) => (
  <AppShell.Navbar p="xs" withBorder={false} className={classes.navbar}>
    {navigation.map((item) => (
      <NavLink
        key={item.to}
        label={item.name}
        leftSection={item.icon}
        onClick={onNavigate}
        className={classes.link}
        renderRoot={(props) => <RouterNavLink to={item.to} {...props} />}
      />
    ))}
  </AppShell.Navbar>
)

AppSidebar.propTypes = {
  onNavigate: PropTypes.func,
}

export default AppSidebar
