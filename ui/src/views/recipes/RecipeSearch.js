import React, { useState } from 'react'
import {
  CButton,
  CCard,
  CCardBody,
  CCardFooter,
  CCardHeader,
  CCardTitle,
  CCol,
  CForm,
  CFormInput,
  CFormSelect,
  CInputGroup,
  CInputGroupText,
  CRow,
} from '@coreui/react'
import { RequireAuth } from 'src/components'
import { searchRecipe } from 'src/services/apiService'
import RecipeSearchCard from 'src/views/recipes/RecipeSearchCard'
import RecipePagination from 'src/views/recipes/RecipePagination'

const RecipeList = () => {
  const [query, setQuery] = useState('')
  const [sortBy, setSortBy] = useState('')
  const [minCalories, setMinCalories] = useState('')
  const [maxCalories, setMaxCalories] = useState('')
  const [mealType, setMealType] = useState('')
  const [dirtyForm, setDirtyForm] = useState(false)

  const [previousQuery, setPreviousQuery] = useState('')
  const [rowsData, serRowsData] = useState({ result: [], total: 0, pageSize: 12, pageNo: 1 })

  const validQuery = () => !!query && query.length >= 3
  const sameQuery = () => query.trim() === previousQuery

  const reset = () => {
    setQuery('')
    setSortBy('')
    setMinCalories('')
    setMaxCalories('')
    setMealType('')
  }

  const makeDirty = () => setDirtyForm(true)

  const searchForRecipe = async (event) => {
    event.preventDefault()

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

    if (sortBy) {
      const values = sortBy.split(':')
      opts.sortBy = values[0]
      opts.sortOrder = values[1]
    }

    if (mealType) {
      opts.mealType = mealType
    }

    if (minCalories) {
      opts.minCalories = minCalories
    }

    if (maxCalories) {
      opts.maxCalories = maxCalories
    }

    const response = await searchRecipe(query, opts)

    serRowsData(response)
    setPreviousQuery(query.trim())
    setDirtyForm(false)
  }

  const havingResult = () => rowsData?.result?.length > 0

  const isValidForm = () => {
    return validQuery() && (dirtyForm || !sameQuery())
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
                  <CCol xs={12} md={8}>
                    <CInputGroup className="mb-2">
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
                  <CCol xs={12} md={4}>
                    <CInputGroup className="mb-2">
                      <CInputGroupText>Sort By</CInputGroupText>
                      <CFormSelect
                        value={sortBy}
                        onChange={(e) => {
                          setSortBy(e.target.value)
                          makeDirty()
                        }}
                        options={[
                          { label: '---' },
                          { value: 'calories:asc', label: 'Calories (Asc)' },
                          { value: 'calories:desc', label: 'Calories (Desc)' },
                          { value: 'healthiness:asc', label: 'Healthiness (Asc)' },
                          { value: 'healthiness:desc', label: 'Healthiness (Desc)' },
                          { value: 'time:asc', label: 'Time (Asc)' },
                          { value: 'time:desc', label: 'Time (Desc)' },
                        ]}
                      ></CFormSelect>
                    </CInputGroup>
                  </CCol>
                  <CCol xs={12} md={6} xl={4}>
                    <CInputGroup className="mb-2">
                      <CInputGroupText>Min Calories</CInputGroupText>
                      <CFormSelect
                        options={[{ label: '0' }, '50', '100', '150']}
                        value={minCalories}
                        onChange={(e) => {
                          setMinCalories(e.target.value)
                          makeDirty()
                        }}
                      ></CFormSelect>
                      <CInputGroupText>kcal</CInputGroupText>
                    </CInputGroup>
                  </CCol>
                  <CCol xs={12} md={6} xl={4}>
                    <CInputGroup className="mb-2">
                      <CInputGroupText>Max Calories</CInputGroupText>
                      <CFormSelect
                        value={maxCalories}
                        onChange={(e) => {
                          setMaxCalories(e.target.value)
                          makeDirty()
                        }}
                        options={[
                          { label: 'Unlimited' },
                          { value: '200', label: '200' },
                          { value: '300', label: '300' },
                          { value: '400', label: '400' },
                          { value: '500', label: '500' },
                          { value: '600', label: '600' },
                        ]}
                      ></CFormSelect>
                      <CInputGroupText>kcal</CInputGroupText>
                    </CInputGroup>
                  </CCol>
                  <CCol xs={12} md={6} xl={4}>
                    <CInputGroup className="mb-2">
                      <CInputGroupText>Meal Type</CInputGroupText>
                      <CFormSelect
                        value={mealType}
                        onChange={(e) => {
                          setMealType(e.target.value)
                          makeDirty()
                        }}
                        options={[
                          { label: 'N/A' },
                          { value: 'main course', label: 'Main Course' },
                          { value: 'dessert', label: 'Dessert' },
                          { value: 'drink', label: 'Drink' },
                          { value: 'breakfast', label: 'Breakfast' },
                          { value: 'side dish', label: 'Side dish' },
                        ]}
                      ></CFormSelect>
                    </CInputGroup>
                  </CCol>
                </CRow>
                <CRow className="g-3">
                  <CCol xs={12}>
                    <div className="d-grid gap-2 d-md-flex justify-content-md-end">
                      <CButton color="light" type="button" onClick={reset}>
                        Clear
                      </CButton>
                      <CButton color="primary" type="submit" disabled={!isValidForm()}>
                        Search
                      </CButton>
                    </div>
                  </CCol>
                </CRow>
              </CCardBody>
            </CForm>
          </CCard>
        </CCol>
      </CRow>

      <CCard>
        <CCardHeader>Result</CCardHeader>
        <CCardBody>
          <CRow
            xs={{ cols: 1, gutter: 4 }}
            md={{ cols: havingResult() ? 4 : 2 }}
            className="justify-content-around"
          >
            {havingResult() ? (
              rowsData.result.map((row) => (
                <CCol key={row.id} xs>
                  <RecipeSearchCard
                    title={row.title}
                    imgSrc={row.image}
                    model={row}
                  ></RecipeSearchCard>
                </CCol>
              ))
            ) : (
              <CCol key={0}>
                <CCard>
                  <CCardBody>
                    <CCardTitle as="h6">
                      {previousQuery
                        ? `No Result found for query "${previousQuery}"`
                        : 'Search is not started yet'}
                    </CCardTitle>
                  </CCardBody>
                  <CCardFooter>
                    <small className="text-body-secondary">
                      {previousQuery
                        ? 'Please try to change your query'
                        : 'Start your search to see result'}
                    </small>
                  </CCardFooter>
                </CCard>
              </CCol>
            )}
          </CRow>
        </CCardBody>
        <RecipePagination
          currenPage={rowsData.pageNo}
          pageSize={rowsData.pageSize}
          total={rowsData.total}
          hasResult={havingResult()}
          visiblePagination={10}
          onClick={searchForRecipe}
        ></RecipePagination>
      </CCard>
    </RequireAuth>
  )
}

export default RecipeList
