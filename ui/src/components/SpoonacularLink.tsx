import { Anchor, type AnchorProps } from '@mantine/core'

// The link back to Spoonacular that its free plan, which the app runs on, asks for ("Backlink Required" on its pricing
// page). The demo build shows none: none of its data comes from Spoonacular.
const SpoonacularLink = (props: AnchorProps) => (
  <Anchor href="https://spoonacular.com/food-api" target="_blank" rel="noreferrer" {...props}>
    Spoonacular
  </Anchor>
)

export default SpoonacularLink
