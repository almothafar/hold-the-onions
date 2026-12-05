import type { Ref } from 'react'
import { Box, Group, Pagination } from '@mantine/core'

// Before the first results there is no current page, only a disabled 1.
const noCurrentPage = () => ({ active: false, 'aria-current': undefined })

interface RecipePaginationProps {
  ref?: Ref<HTMLElement>
  currentPage: number
  lastPageNo: number
  hasResult: boolean
  disabled: boolean
  onChange: (pageNo: number) => void
}

// The first and the last page, and two either side of the current one, with dots for the pages between. The api says
// which page is the last: it can come before the page of the last result, which Spoonacular can't always reach.
const RecipePagination = ({
  ref,
  currentPage,
  lastPageNo,
  hasResult,
  disabled,
  onChange,
}: RecipePaginationProps) => {
  const noOfPages = hasResult && lastPageNo > 0 ? lastPageNo : 1

  return (
    <Box ref={ref} component="nav" aria-label="Pages">
      <Pagination.Root
        total={noOfPages}
        value={currentPage}
        onChange={onChange}
        disabled={!hasResult || disabled}
        siblings={2}
        getItemProps={hasResult ? undefined : noCurrentPage}
      >
        <Group gap={5} justify="center">
          <Pagination.Previous aria-label="Previous page" />
          <Pagination.Items />
          <Pagination.Next aria-label="Next page" />
        </Group>
      </Pagination.Root>
    </Box>
  )
}

export default RecipePagination
