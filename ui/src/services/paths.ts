// The gateway's paths that apiService calls, under /api. The demo build's transport answers the same ones, so the two
// can't drift apart.
export const RANDOM_JOKE_URL = '/jokes/random'
export const RANDOM_TRIVIA_URL = '/trivia/random'
export const SEARCH_RECIPE_URL = '/recipes'
export const RECIPE_DETAILS_URL = (id: number) => `/recipes/${id}`
export const LOGIN_URL = '/auth/login'
export const REFRESH_URL = '/auth/refresh'
export const LOGOUT_URL = '/auth/logout'
