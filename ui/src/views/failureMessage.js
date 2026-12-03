const relativeTime = new Intl.RelativeTimeFormat('en')

// When a 429 says the request works again, as "in 6 seconds" or "in 48 minutes". The gateway's limits per client send
// Retry-After in seconds; Spoonacular's own limit, which the api passes on as a 429 too, counts a minute's requests and
// sends none.
export const retryTime = (response) => {
  const seconds = Number(response.headers?.['retry-after'])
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

// What a failed request for recipes says, in the words of the page that sent it. The api answers 503 only when
// Spoonacular's daily quota is used up, and a down api or gateway answers 500 or 502, so a 503 means nothing else. A 429
// means too many requests in too short a time, so trying again at once would fail too: tooMany gets when it works again.
export const failureMessage = (error, { quotaUsedUp, tooMany, otherwise }) => {
  switch (error.response?.status) {
    case 503:
      return quotaUsedUp
    case 429:
      return tooMany(retryTime(error.response))
    default:
      return otherwise
  }
}
