import { render, screen } from '@testing-library/react'
import { MantineProvider } from '@mantine/core'
import { describe, expect, it } from 'vitest'
import AppFooter from 'src/components/AppFooter'

describe('AppFooter', () => {
  it('links back to Spoonacular, where the recipes come from', () => {
    render(
      <MantineProvider env="test">
        <AppFooter />
      </MantineProvider>,
    )

    expect(screen.getByText(/Recipes from/)).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Spoonacular' })).toHaveAttribute(
      'href',
      'https://spoonacular.com/food-api',
    )
  })
})
