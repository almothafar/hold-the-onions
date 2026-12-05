import { AxiosError, AxiosHeaders, type InternalAxiosRequestConfig } from 'axios'

// A failed answer as axios rejects it: the status and headers come on the error's response, the headers' names in
// lower case.
export const failedWith = (status: number, headers: Record<string, string> = {}) => {
  const config: InternalAxiosRequestConfig = { headers: new AxiosHeaders() }
  return new AxiosError(
    `Request failed with status code ${status}`,
    AxiosError.ERR_BAD_RESPONSE,
    config,
    undefined,
    { status, statusText: '', headers, config, data: { status } },
  )
}
