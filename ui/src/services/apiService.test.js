import { beforeEach, describe, expect, it, vi } from 'vitest'
import { fetchJoke, fetchTrivia, searchDetails, searchRecipe } from 'src/services/apiService'
import { userLogin, userLogout } from 'src/services/authService'

// The gateway, faked at axios' transport: every request apiService sends lands here and gets an empty 200.
const gateway = vi.hoisted(() => ({ requests: [] }))

vi.mock('axios', async (importOriginal) => {
  const { default: axios } = await importOriginal()
  const adapter = async (config) => {
    gateway.requests.push(config)
    return { data: {}, status: 200, statusText: 'OK', headers: {}, config }
  }
  return { default: { ...axios, create: (config) => axios.create({ ...config, adapter }) } }
})

const sentAuthorization = () => gateway.requests.at(-1).headers.get('Authorization')

describe('apiService', () => {
  beforeEach(() => {
    gateway.requests = []
  })

  it.each([
    ['a recipe search', () => searchRecipe('honey')],
    ['recipe details', () => searchDetails(42)],
  ])('sends the logged-in user’s token with %s', async (_, call) => {
    await userLogin('tester', 'secret1')

    await call()

    expect(sentAuthorization()).toBe('Bearer this-is-mock')
  })

  // What the login page shows: the gateway routes it without a token.
  it.each([
    ['/api/trivia/random', fetchTrivia],
    ['/api/jokes/random', fetchJoke],
  ])('asks for %s', async (path, call) => {
    await call()

    const request = gateway.requests.at(-1)
    expect(request.baseURL + request.url).toBe(path)
  })

  it('sends no Authorization header when nobody is logged in', async () => {
    await searchRecipe('honey')

    expect(sentAuthorization()).toBeUndefined()
  })

  it('stops sending the token after logout', async () => {
    await userLogin('tester', 'secret1')
    await userLogout()

    await searchRecipe('honey')

    expect(sentAuthorization()).toBeUndefined()
  })
})
