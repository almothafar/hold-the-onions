import { AxiosError } from 'axios'

// A failed answer as axios rejects it: the status and headers come on the error's response, the headers' names in
// lower case.
export const failedWith = (status, headers = {}) =>
  new AxiosError(
    `Request failed with status code ${status}`,
    AxiosError.ERR_BAD_RESPONSE,
    undefined,
    undefined,
    { status, headers, data: { status } },
  )
