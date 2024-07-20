import React from 'react'
import CIcon from '@coreui/icons-react'
import { cilFastfood } from '@coreui/icons'
import { CNavItem } from '@coreui/react'

const _nav = [
  {
    component: CNavItem,
    name: 'Recipe List',
    to: '/recipes',
    icon: <CIcon icon={cilFastfood} customClassName="nav-icon" />,
  },
]

export default _nav
