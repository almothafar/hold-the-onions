const relativeTime = new Intl.RelativeTimeFormat('en')

// When a 429 says the request works again, as "in 6 seconds" or "in 48 minutes". The gateway's limit per client sends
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
