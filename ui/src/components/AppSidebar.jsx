import { NavLink as RouterNavLink } from 'react-router'
import { NavLink } from '@mantine/core'
import PropTypes from 'prop-types'

import navigation from 'src/_nav'

// React Router's NavLink marks the current page with aria-current, which Mantine's NavLink styles as active.
const AppSidebar = ({ onNavigate }) =>
  navigation.map((item) => (
    <NavLink
      key={item.to}
      label={item.name}
      leftSection={item.icon}
      onClick={onNavigate}
      renderRoot={(props) => <RouterNavLink to={item.to} {...props} />}
    />
  ))

AppSidebar.propTypes = {
  onNavigate: PropTypes.func,
}

export default AppSidebar
