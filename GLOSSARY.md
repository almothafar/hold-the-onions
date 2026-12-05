# Hold the Onions

Recipe search on top of the Spoonacular food API. This glossary pins down the terms the code, the API and the UI use, so they don't drift. Where our name differs from Spoonacular's, both are given, because the translation between them is where bugs live.

## Language

**Recipe**:
A Spoonacular recipe, identified by its Spoonacular id. Search results and recipe details are both recipes; details carry more fields.
_Avoid_: meal, dish.

**Recipe search**:
`GET /api/recipes`: finds recipes matching a query and optional search options, one page at a time. Backed by Spoonacular's `complexSearch` with nutrition included.

**Query**:
The free text a recipe search matches against recipe names and ingredients. Required.
_Avoid_: keyword, term.

**Search options**:
The optional filters on a recipe search: include ingredients, exclude ingredients, min/max calories, meal type, plus sort field and order. Only the names listed in `api.recipe.search.allowedParams` are accepted; with `strictParams` on, any other parameter is a 400.
_Avoid_: filters, extra params.

**Page number** (`pageNo`):
The 1-based page of results in our API. Spoonacular has no page number; it takes an `offset`, the number of results to skip, which `SpoonacularClient` derives from the page number and page size.
_Avoid_: offset (Spoonacular's term), page index.

**Page size** (`pageSize`):
How many recipes one page holds, 5 to 50. Spoonacular calls it `number`.
_Avoid_: limit, count.

**Last page number** (`lastPageNo`):
The last page of a recipe search the api can return, sent with every page. It is the page holding the last result, or an earlier one when Spoonacular can't skip that far (it skips at most 900 results), and 1 for a search that found nothing.
_Avoid_: page count, total pages.

**Recipe details**:
`GET /api/recipes/{id}`: one recipe with its full nutrition. Accepts excluded ingredients (see below).

**Source**:
The website a recipe comes from, as Spoonacular gives it: its name (`sourceName`) and the recipe's page there (`sourceUrl`). Recipe details credit it, linked, as Spoonacular's terms ask.
_Avoid_: author, origin.

**Nutrition**:
A recipe's nutrients, properties, ingredients and weight, as Spoonacular reports them.

**Nutrient**:
A named amount with a unit and, where known, a percentage of daily needs, such as Calories, Fat or Sugar. Modelled by `NutritionUnitDTO`, which also models ingredient amounts and weight.

**Ingredient**:
One item of a recipe, with its amount, unit and its own nutrients.

**Calories**:
The recipe's calories as Spoonacular reports them: the `Calories` entry among the recipe's nutrients.
_Avoid_: total calories, kcal (that is the unit).

**Calculated calories**:
Calories we compute by adding up the `Calories` nutrient of each of the recipe's ingredients, after any excluded ingredients have been removed. It is not a Spoonacular value and need not match calories.
_Avoid_: adjusted calories, net calories, real calories.

**Excluded ingredients**:
Two meanings, one name. In a recipe search, they are passed to Spoonacular so recipes containing them are left out. In recipe details, they are removed from that recipe's ingredient list before calculated calories are computed; the recipe itself is still returned. Matching is case-insensitive.

**Meal type**:
The kind of dish to search for (main course, dessert, drink, …), the `MealType` enum. Spoonacular's parameter is `type`.
_Avoid_: category, dish type.

**Rating**:
Spoonacular's recipe score (`spoonacularScore`), shown in the UI as a percentage.
_Avoid_: stars, likes.

**Price**:
Spoonacular's price per serving (`pricePerServing`), passed through unchanged.

**Gateway**:
The entry point on `:9000`. It answers logins, lets a request through to a path that isn't public only with a valid access token, routes `/api/**` to the api, and holds each client to its rate limits.
_Avoid_: proxy, API gateway service.

**Spoonacular**:
The third-party food API behind every recipe. Quota-limited per key; the key comes from `SPOONACULAR_API_KEY` and never leaves the api.

**Login**:
Proving to the gateway, with a username and a password, that you are one of its users (`POST /api/auth/login`). It answers with an access token and a refresh token, and goes on until you log out or for 8 hours at most (`gateway.auth.login-lifetime`). The users come from the gateway's configuration: there is no sign-up and no password reset.
_Avoid_: sign-in, mock login.

**Access token**:
What a login answers with: a JWT the gateway signs, naming the user and accepted for 15 minutes, or until its login ends if that comes sooner, sent as `Authorization: Bearer <token>` to every path that isn't public. The page keeps it in memory only, and gets a new one with the refresh token. A gateway restart makes every one invalid.
_Avoid_: session, bearer token (Bearer is how it is sent, not what it is).

**Refresh token**:
What keeps a login going without the password: a random value in a cookie that scripts can't read and that only the gateway's `/api/auth` paths get. `POST /api/auth/refresh` swaps it for a new access token and the next refresh token. Each works once: one used a second time ends its login, and logging out ends it too. A gateway restart ends every login.
_Avoid_: session cookie, remember-me token.

**Public path**:
A path anyone may call without a login: the joke, the trivia, the API docs, the login itself and the health check (`gateway.auth.public-paths`). Every other path needs an access token, so a new route starts closed.
_Avoid_: open route, unprotected route.

**Joke**:
A random food joke from Spoonacular (`GET /api/jokes/random`), which Spoonacular marks as for adults. The login page shows one in place of the trivia only when you ask for one, and goes back to the same trivia without another call. A public path. A joke about religion is skipped: the api recognises it by the phrases in `api.jokes.blocked-phrases` and asks for another, up to three tries, then answers one from the pool or a fallback joke. Every try counts against the jokes' fetch limit.

**Trivia**:
A random food fact from Spoonacular (`GET /api/trivia/random`), what the login page shows first on every visit. A public path, and not filtered: it states facts. Asked for under a fetch limit of its own.

**Fetch limit**:
How often the api asks Spoonacular for jokes, or for trivia, for all callers together: at most a number of calls in any period of a set length (`api.jokes.fetch-limit`, `api.trivia.fetch-limit`). It counts calls, not points, and doesn't see what searches spend: the quota reserve does. Past it, the api answers without asking: from the pool when that is switched on, otherwise the fallback text. A call Spoonacular answers with an error doesn't count, since it charges nothing for one; a call that gets no answer, such as a timeout, does.
_Avoid_: rate limit (the gateway's limits per client), quota (Spoonacular's points per key and day).

**Pool**:
The jokes, and the trivia, the api fetched from Spoonacular in the last 59 minutes. When it has no new text to answer, past the fetch limit for one or below the quota reserve, it answers one of them instead of the fallback text. A joke skipped as about religion never joins it. Switched on in `application.yaml` (`api.pool.enabled`): Spoonacular's FAQ allows caching for at most an hour, though its terms also ask for its written permission, which was asked for and never came. The api keeps each text a minute less than the hour and drops it then, even when nothing asks for anything, so a text dropped a little late is still gone within the hour. Switched off, the api keeps nothing and browsers keep a text for 30 seconds; switched on, browsers keep nothing, so every click asks the api again.

**Recipe cache**:
Spoonacular's answers to recipe searches and recipe details, which the api keeps in memory for 59 minutes (`api.recipe-cache`), so the same request asked for again in that time costs no points. Only the same request finds an answer: the same query, search options, page and page size, or the same recipe. A search is the same in any case or spacing and with its ingredients in any order, which Spoonacular answers alike: "Pasta" and "pasta" are one search. A recipe's excluded ingredients are left out of each copy read from it, so one answer serves every set of them. Errors are never kept, since Spoonacular charges nothing for them. Spoonacular's FAQ allows caching for at most an hour, as for the pool, and the api keeps an answer a minute less, as it keeps a text in the pool; its terms also ask for its written permission. A restart empties it.
_Avoid_: pool (the jokes and trivia).

**Quota reserve**:
The points of Spoonacular's daily quota the api keeps for searches (`api.quota.reserve`). Every answer Spoonacular charges for says how many points are left (`X-API-Quota-Left`). While the latest one, a search's included, says fewer than the reserve, the api asks for no jokes or trivia and answers as past the fetch limit. It asks again once a later answer shows the reserve left, or at midnight UTC, when the quota resets. Before the day's first charged answer it asks as usual. Searches are never stopped.

**Rate limit**:
How often each client may ask the gateway for something that costs, a minute and a day, each kind counted on its own: recipe searches and recipe details together, 10 and 30, set by `RateLimitPerClient` on the recipes route in the gateway's `application.yaml`; login attempts, right or wrong, 5 and 30 (`gateway.auth.login-rate-limit`); and refreshes, 10 and 500 (`gateway.auth.refresh-rate-limit`). Requests come back one at a time, evenly over the minute or the day, so a client may make up to twice as many in any one minute or day. A client is an IP address, which the UI's nginx passes on in `X-Forwarded-For`. Past a limit, the gateway answers 429 with `Retry-After` and does nothing else: it passes no recipe request on, checks no password, and leaves the refresh cookie as it was, so the login goes on. The counts live in the gateway's memory, so a restart starts them again. It holds back one client, not all of them together: many clients can still use up the quota, or try many passwords.
_Avoid_: fetch limit (the api's, on jokes and trivia, for all callers together), throttling.
