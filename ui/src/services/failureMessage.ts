// The gateway's answer to a failed call, as axios rejects it: the status and the headers, their names in lower case.
interface FailedAnswer {
  status?: unknown
  headers?: Record<string, unknown>
}

// Read by shape, so that whatever was thrown can be asked: a timeout, or a failure other than an answer, has none.
const answerTo = (error: unknown): FailedAnswer | undefined =>
  (error as { response?: FailedAnswer } | null | undefined)?.response

// The status the gateway answered a failed call with, or undefined when no answer came.
export const statusOf = (error: unknown): number | undefined => {
  const status = answerTo(error)?.status
  return typeof status === 'number' ? status : undefined
}

const relativeTime = new Intl.RelativeTimeFormat('en')

// When a 429 says the request works again, as "in 6 seconds" or "in 48 minutes". The gateway's limits per client send
// Retry-After in seconds; Spoonacular's own limit, which the api passes on as a 429 too, counts a minute's requests and
// sends none.
const retryTime = (answer: FailedAnswer | undefined): string => {
  const seconds = Number(answer?.headers?.['retry-after'])
  if (!(seconds > 0)) {
    return 'in about a minute'
  }
  if (seconds < 60) {
    return relativeTime.format(seconds, 'second')
  }
  return seconds < 3600
    ? relativeTime.format(Math.ceil(seconds / 60), 'minute')
    : relativeTime.format(Math.ceil(seconds / 3600), 'hour')
}

// What a page says for each failure it can meet.
export interface FailureWords {
  wrongCredentials?: string
  quotaUsedUp?: string
  tooMany?: (retryTime: string) => string
  otherwise: string
}

// What a failed call to the gateway says, in the words of the page that made it: each page names the failures it can
// meet, and otherwise says the rest. A 401 is a wrong username or password only to the login page. The api answers 503
// only when Spoonacular's daily quota is used up, and a down api or gateway answers 500 or 502, so a 503 means nothing
// else. A 429 means too many requests in too short a time, so trying again at once would fail too: tooMany gets when it
// works again.
export const failureMessage = (
  error: unknown,
  { wrongCredentials, quotaUsedUp, tooMany, otherwise }: FailureWords,
): string => {
  switch (statusOf(error)) {
    case 401:
      return wrongCredentials ?? otherwise
    case 503:
      return quotaUsedUp ?? otherwise
    case 429:
      return tooMany ? tooMany(retryTime(answerTo(error))) : otherwise
    default:
      return otherwise
  }
}
