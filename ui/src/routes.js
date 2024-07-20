import React from 'react'

const RecipeList = React.lazy(() => import('./views/recipes/RecipeSearch'))

const routes = [
  { path: '/', exact: true, name: 'Home' },
  { path: '/list', name: 'Recipe List', element: RecipeList },
]

export default routes
