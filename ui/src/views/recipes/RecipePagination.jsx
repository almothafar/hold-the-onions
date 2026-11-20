import { Box, Group, Pagination } from '@mantine/core'
import PropTypes from 'prop-types'

// The same window as before: the first and the last few pages, with dots between when there are more, wherever the
// current page is. #22 replaces it with a window around the current page, which Mantine's <Pagination.Items> draws.
const RecipePagination = (props) => {
  const {
    currentPage,
    total,
    pageSize,
    hasResult,
    disabled,
    onChange,
    visiblePagination = 8,
  } = props

  const noOfPages = hasResult && total > 0 && pageSize ? Math.ceil(total / pageSize) : 1
  const pages = Array.from({ length: noOfPages }, (_, index) => index + 1)

  const needSpacer = noOfPages > visiblePagination
  const dividend = needSpacer ? visiblePagination : noOfPages
  const firstPart = Math.ceil(dividend / 2)
  const secondPart = Math.floor(dividend / 2)

  const control = (page) => (
    <Pagination.Control
      key={page}
      active={hasResult && page === currentPage}
      aria-current={hasResult && page === currentPage ? 'page' : undefined}
      onClick={() => onChange(page)}
    >
      {page}
    </Pagination.Control>
  )

  return (
    <Box component="nav" aria-label="Pages">
      <Pagination.Root
        total={noOfPages}
        value={currentPage}
        onChange={onChange}
        disabled={!hasResult || disabled}
      >
        <Group gap={5} justify="center">
          <Pagination.Previous aria-label="Previous page" />
          {pages.slice(0, firstPart).map(control)}
          {needSpacer && <Pagination.Dots />}
          {secondPart > 0 && pages.slice(-secondPart).map(control)}
          <Pagination.Next aria-label="Next page" />
        </Group>
      </Pagination.Root>
    </Box>
  )
}

RecipePagination.propTypes = {
  hasResult: PropTypes.bool,
  disabled: PropTypes.bool,
  currentPage: PropTypes.number,
  total: PropTypes.number,
  pageSize: PropTypes.number,
  visiblePagination: PropTypes.number,
  onChange: PropTypes.func,
}

export default RecipePagination
