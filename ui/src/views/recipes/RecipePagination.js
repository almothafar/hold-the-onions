import React from 'react'
import { CPagination, CPaginationItem } from '@coreui/react'
import PropTypes from 'prop-types'

const RecipePagination = (props) => {
  const { currenPage, total, pageSize, hasResult, onClick, visiblePagination = 8, ...rest } = props

  const pages = []

  const noOfPages = total && pageSize ? Math.ceil(total / pageSize) : 1

  if (hasResult && total > 0) {
    for (let page = 1; page <= noOfPages; page++) {
      pages.push(
        <CPaginationItem key={page} data-page={page} active={page === currenPage} onClick={onClick}>
          {page}
        </CPaginationItem>,
      )
    }
  } else {
    pages.push(
      <CPaginationItem key={1} disabled>
        1
      </CPaginationItem>,
    )
  }

  const needSpacer = noOfPages > visiblePagination
  const dividend = needSpacer ? visiblePagination : noOfPages
  const firstPart = Math.ceil(dividend / 2)
  const secondPart = Math.floor(dividend / 2)

  return (
    <CPagination align="center">
      <CPaginationItem
        key="previous"
        data-page-operation="previous"
        disabled={currenPage <= 1}
        onClick={onClick}
      >
        Previous
      </CPaginationItem>
      {pages.slice(0, firstPart)}
      {needSpacer ? [<CPaginationItem key="dots">...</CPaginationItem>] : ''}
      {secondPart ? pages.slice(-secondPart, pages.length) : ''}
      <CPaginationItem
        key="next"
        data-page-operation="next"
        disabled={!hasResult || currenPage === noOfPages}
        onClick={onClick}
      >
        Next
      </CPaginationItem>
    </CPagination>
  )
}

RecipePagination.propTypes = {
  hasResult: PropTypes.bool,
  currenPage: PropTypes.number,
  total: PropTypes.number,
  pageSize: PropTypes.number,
  visiblePagination: PropTypes.number,
  onClick: PropTypes.func,
}

export default RecipePagination
