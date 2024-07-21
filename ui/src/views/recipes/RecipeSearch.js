import React, { useState } from 'react'
import {
  CButton,
  CCard,
  CCardBody,
  CCardHeader,
  CCol,
  CForm,
  CFormInput,
  CInputGroup,
  CInputGroupText,
  CPagination,
  CPaginationItem,
  CRow,
  CTable,
  CTableBody,
  CTableDataCell,
  CTableHead,
  CTableHeaderCell,
  CTableRow,
} from '@coreui/react'
import { RequireAuth } from 'src/components'
import { searchRecipe } from 'src/services/apiService'

const RecipeList = () => {
  const [query, setQuery] = useState('')
  const [previousQuery, setPreviousQuery] = useState('')
  const [rowsData, serRowsData] = useState({ result: [], total: 0, pageSize: 15, pageNo: 1 })

  const validQuery = () => !!query && query.length >= 3
  const sameQuery = () => query.trim() === previousQuery

  const searchForRecipe = async (event) => {
    const pageNoOperationAttr = event.currentTarget.getAttribute('data-page-operation')
    const pageNoAttr = event.currentTarget.getAttribute('data-page')

    let newPage = rowsData.pageNo

    if (!!pageNoOperationAttr) {
      if (pageNoOperationAttr === 'next') {
        newPage++
      } else {
        newPage--
      }
    } else {
      // In case not operation (next/previous) then it is a submit or select page
      // So, In case page selected, it will be available on pageNoAttr, otherwise reset the page
      newPage = pageNoAttr || 1
    }

    const opts = {
      pageSize: rowsData.pageSize,
      pageNo: newPage,
    }

    const response = await searchRecipe(query, opts)
    console.log(response)
    serRowsData(response)
    setPreviousQuery(query.trim())
  }

  const havingResult = () => rowsData?.result?.length > 0

  const isValidForm = () => {
    return validQuery() && !sameQuery()
  }

  const pagination = () => {
    const pages = []

    if (havingResult() && total > 0) {
      const total = rowsData.total

      let noOfPages = Math.ceil(total / rowsData.pageSize)
      for (let page = 1; page <= noOfPages; page++) {
        pages.push(
          <CPaginationItem
            key={page}
            data-page={page}
            active={page === rowsData.pageNo}
            onClick={searchForRecipe}
          >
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
    return (
      <CPagination align="center">
        <CPaginationItem
          key="previous"
          data-page-operation="previous"
          disabled={rowsData.pageNo <= 1}
          onClick={searchForRecipe}
        >
          Previous
        </CPaginationItem>
        {pages}
        <CPaginationItem
          key="next"
          data-page-operation="next"
          disabled={!havingResult() && rowsData.pageNo > 1}
          onClick={searchForRecipe}
        >
          Next
        </CPaginationItem>
      </CPagination>
    )
  }

  return (
    <RequireAuth>
      <CRow>
        <CCol xs={12}>
          <CCard className="mb-4">
            <CForm onSubmit={searchForRecipe}>
              <CCardHeader>
                <strong>Recipe Search</strong>
              </CCardHeader>
              <CCardBody>
                <p className="text-body-secondary">
                  Please define query for recipe that you want to search for, can contains a name of
                  recipe or ingredient
                </p>

                <CRow className="g-3">
                  <CCol xs>
                    <CInputGroup className="mb-3">
                      <CInputGroupText id="basic-addon3">Query</CInputGroupText>
                      <CFormInput
                        value={query}
                        onChange={(e) => setQuery(e.target.value)}
                        placeholder="Try search for (Honey)"
                        feedbackInvalid="Query is required"
                        minLength={3}
                        required
                      />
                    </CInputGroup>
                  </CCol>
                </CRow>
                <CRow className="g-3">
                  <CCol xs={12}>
                    <CButton color="primary" type="submit" disabled={!isValidForm()}>
                      Search
                    </CButton>
                  </CCol>
                </CRow>
              </CCardBody>
            </CForm>
          </CCard>
        </CCol>
      </CRow>

      <CCard>
        <CCardHeader>Header</CCardHeader>
        <CCardBody>
          <CTable striped={havingResult()} hover={havingResult()}>
            <CTableHead>
              <CTableRow>
                <CTableHeaderCell scope="col">#</CTableHeaderCell>
                <CTableHeaderCell scope="col">ID</CTableHeaderCell>
                <CTableHeaderCell scope="col">Title</CTableHeaderCell>
                <CTableHeaderCell scope="col">Image</CTableHeaderCell>
              </CTableRow>
            </CTableHead>
            <CTableBody>
              {havingResult() ? (
                rowsData.result.map((row, index) => (
                  <CTableRow key={row.id}>
                    <CTableHeaderCell scope="row">{index + 1}</CTableHeaderCell>
                    <CTableDataCell>{row.id}</CTableDataCell>
                    <CTableDataCell>{row.title}</CTableDataCell>
                    <CTableDataCell>{row.image}</CTableDataCell>
                  </CTableRow>
                ))
              ) : (
                <CTableRow>
                  <CTableHeaderCell key="0" colSpan={4}>
                    <CCard className="text-center fw-medium">
                      <CCardBody>No result found.</CCardBody>
                    </CCard>
                  </CTableHeaderCell>
                </CTableRow>
              )}
            </CTableBody>
          </CTable>
          {pagination()}
        </CCardBody>
      </CCard>
    </RequireAuth>
  )
}

export default RecipeList
