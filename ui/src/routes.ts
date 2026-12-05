import React from 'react'

// Pages
export const LoginPage = React.lazy(() => import('./views/login/Login'))
export const NotFoundPage = React.lazy(() => import('./views/404/404'))

const RecipeList = React.lazy(() => import('./views/recipes/RecipeSearch'))

const routes = [{ path: '/list', element: RecipeList }]

export default routes
