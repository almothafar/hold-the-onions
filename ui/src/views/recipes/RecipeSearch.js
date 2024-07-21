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
  const [rowsData, serRowsData] = useState({ result: [], total: 0, pageSize: 0, page: 1 })

  const validQuery = () => !!query && query.length >= 3
  const sameQuery = () => query.trim() === previousQuery

  const searchForRecipe = async () => {
    const response = await searchRecipe(query)
    console.log(response)
    serRowsData(response)
    setPreviousQuery(query.trim())
  }

  const isValidForm = () => {
    return validQuery() && !sameQuery()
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
          <CTable striped hover>
            <CTableHead>
              <CTableRow>
                <CTableHeaderCell scope="col">#</CTableHeaderCell>
                <CTableHeaderCell scope="col">ID</CTableHeaderCell>
                <CTableHeaderCell scope="col">Title</CTableHeaderCell>
                <CTableHeaderCell scope="col">Image</CTableHeaderCell>
              </CTableRow>
            </CTableHead>
            <CTableBody>
              {rowsData.result.map((row, index) => (
                <CTableRow key={row.id}>
                  <CTableHeaderCell scope="row">{index + 1}</CTableHeaderCell>
                  <CTableDataCell>{row.id}</CTableDataCell>
                  <CTableDataCell>{row.title}</CTableDataCell>
                  <CTableDataCell>{row.image}</CTableDataCell>
                </CTableRow>
              ))}
            </CTableBody>
          </CTable>
        </CCardBody>
      </CCard>
    </RequireAuth>
  )
}

export default RecipeList
