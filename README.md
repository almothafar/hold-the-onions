<div align="center">

# 🍲 Hold the Onions

**Recipe search on top of the [Spoonacular](https://spoonacular.com/food-api) food API: a React UI, a Spring Cloud gateway and a Spring Boot API, small enough to read in an afternoon and complete enough to learn from.**

[![Backend CI](https://github.com/almothafar/hold-the-onions/actions/workflows/backend.yml/badge.svg)](https://github.com/almothafar/hold-the-onions/actions/workflows/backend.yml)
[![UI CI](https://github.com/almothafar/hold-the-onions/actions/workflows/ui.yml/badge.svg)](https://github.com/almothafar/hold-the-onions/actions/workflows/ui.yml)

![Recipe search results for "pasta", sorted by healthiness](assets/screenshots/search.webp)

**[Try the demo](https://almothafar.github.io/hold-the-onions/demo/)**: the UI in your browser, answering from made-up recipes, with no server behind it.

</div>

## What it does

- **Search recipes** by name or ingredient, with a calorie range, a meal type and a sort order, one page at a time.
- **Open a recipe** to see its ingredients, its nutrients, and its calories next to the calories we calculate from its ingredients.
- **Leave out ingredients** in a recipe's details, and get the calculated calories of the recipe without them.
- **Switch between light and dark**, on a phone as well as on a desktop.

| Recipe details | Dark mode |
| --- | --- |
| ![The details drawer of a baked penne recipe: calories, calculated calories, rating, times and ingredients](assets/screenshots/details.webp) | ![The same search results in the dark colour scheme](assets/screenshots/search-dark.webp) |

The login page opens on a piece of food trivia, and tells a joke only when you ask for one. You log in as one of the users the gateway is given when it starts (see [Run it](#run-it)). The gateway checks the password and answers with an access token that lasts 15 minutes, and a refresh cookie that gets the page a new one whenever it runs out, reloads included. A login lasts until you log out, or 8 hours at most; when it ends on its own, the page goes back to the login page and says so.

<p align="center"><img src="assets/screenshots/login.png" width="640" alt="The login page, with a food fact about honey next to the login form"></p>

## How it fits together

```mermaid
flowchart LR
    browser([Browser]) --> ui["<b>ui</b><br/>React, served by nginx<br/>:3000"]
    ui -- "/api/**" --> gateway["<b>gateway</b><br/>Spring Cloud Gateway<br/>:9000"]
    gateway --> api["<b>api</b><br/>Spring Boot<br/>:8080"]
    api -- "API key" --> spoonacular[("Spoonacular")]
```

- **[`ui/`](ui)** is the React app. In Docker, nginx serves its build and passes every `/api` call on to the gateway; without Docker, Vite's server does both.
- **[`gateway/`](gateway)** answers logins and checks access tokens: `POST /api/auth/login` takes a username and password and answers with a token it signs, which every path needs except the joke, the trivia, the API docs and the login itself, and with a refresh cookie that `POST /api/auth/refresh` swaps for the next token until the login ends. It also limits how often each client may ask for recipes, try to log in and refresh a login. Its routes, the paths that need no login and those limits live in `application.yaml`; Spring Security checks the tokens. Why the gateway issues them itself is in [ADR 0002](docs/adr/0002-gateway-issues-access-tokens.md).
- **[`api/`](api)** calls Spoonacular with the key from `SPOONACULAR_API_KEY`, which never leaves it. It turns Spoonacular's answers into ours, its failures into clear statuses, and translates our 1-based page numbers into Spoonacular's offsets.

| Part | Built with |
| --- | --- |
| api | Java 25, Spring Boot 4.2, `RestClient`, Jackson 3, springdoc-openapi, Gradle 9 |
| gateway | Java 25, Spring Cloud Gateway Server WebMVC (Spring Cloud 2026.0), Spring Security (OAuth2 resource server), Gradle 9 |
| ui | TypeScript 6, React 19, React Router 8, Mantine 9, Tabler icons, axios, Vite 8, Node 26, pnpm, nginx |
| tests | JUnit 5, Mockito, AssertJ, `MockRestServiceServer`; Vitest and Testing Library |

[`GLOSSARY.md`](GLOSSARY.md) pins down what the words mean: "calories" and "calculated calories" are different things, for one.

## Run it

You need a Spoonacular API key: [sign up](https://spoonacular.com/food-api/console#Dashboard), then copy the key from your [profile](https://spoonacular.com/food-api/console#Profile). The free plan has a small daily quota, and every search, recalculation, joke and piece of trivia spends some of it. To save it, the api asks for only so many jokes and pieces of trivia in a set period, for all visitors together, and past that shows a fallback text; `fetch-limit` in [`application.yaml`](api/src/main/resources/application.yaml) sets how many and how long. The api also stops asking while Spoonacular says fewer points are left for the day than `api.quota.reserve`, so searches keep them. With `api.pool.enabled` there, on as shipped, it shows one it fetched in the last 59 minutes instead, and `api.recipe-cache` answers the same recipe search or recipe details asked for again within 59 minutes without asking Spoonacular. Spoonacular's FAQ allows caching for up to an hour, but its terms ask for its written permission as well: switch both off if you would rather have that first. The gateway lets each client, by IP address, make 10 recipe searches and recipe details a minute and 30 a day, set on the recipes route in [`gateway/src/main/resources/application.yaml`](gateway/src/main/resources/application.yaml); past that, it answers 429 and says when to try again.

You also pick who may log in. The gateway takes its users from its environment, `GATEWAY_AUTH_USERS_0_USERNAME` and `GATEWAY_AUTH_USERS_0_PASSWORD`, then `_1_` and so on for more, and doesn't start without one. A password may have up to 72 bytes. The examples below give it one user. Each client, by IP address, may try to log in 5 times a minute and 30 a day, and refresh a login 10 times a minute and 500 a day (`login-rate-limit` and `refresh-rate-limit` in the gateway's `application.yaml`); past that, the gateway answers 429 and says when to try again. The refresh cookie is `Secure`, which browsers keep only over HTTPS or on `localhost`: served anywhere else over plain HTTP, a login lasts no longer than its first access token.

### With Docker

```bash
SPOONACULAR_API_KEY=<your key> GATEWAY_AUTH_USERS_0_USERNAME=<a username> GATEWAY_AUTH_USERS_0_PASSWORD=<a password> docker compose up --build
```

In PowerShell:

```powershell
$env:SPOONACULAR_API_KEY = '<your key>'; $env:GATEWAY_AUTH_USERS_0_USERNAME = '<a username>'; $env:GATEWAY_AUTH_USERS_0_PASSWORD = '<a password>'; docker compose up --build
```

Then open http://localhost:3000 and log in as that user. compose passes the gateway one user; add lines for `_1_` and on to its `environment` in [`compose.yaml`](compose.yaml) for more. The gateway's port, 9000, is open to this machine only: the gateway takes a client's address from a header the UI's nginx sets, and anyone else reaching it could send their own.

### Without Docker

You need JDK 25, Node 26 and pnpm (`npm install --global --allow-scripts=pnpm pnpm`; it switches itself to the version `ui/package.json` pins). Start each part in its own terminal:

```bash
cd api && SPOONACULAR_API_KEY=<your key> ./gradlew bootRun   # :8080
cd gateway && GATEWAY_AUTH_USERS_0_USERNAME=<a username> GATEWAY_AUTH_USERS_0_PASSWORD=<a password> ./gradlew bootRun   # :9000
cd ui && pnpm install && pnpm start                          # :3000
```

`SPRING_PROFILES_ACTIVE=dev` turns on DEBUG logs in the api and the gateway.

## Use the API

Swagger UI is at http://localhost:9000/api/swagger-ui/index.html, or on `:8080` when the api runs on its own. Through the gateway, recipes need an access token: log in as below, then press **Authorize** and paste the `accessToken`. The api on its own checks no token.

Log in as one of the gateway's users:

```bash
curl -X POST 'http://localhost:9000/api/auth/login' \
  --header 'Content-Type: application/json' \
  --data '{"username": "<a username>", "password": "<a password>"}'
```

It answers `{"accessToken": "…", "expiresIn": 900}`. Send that token with each recipe request below, until it runs out 15 minutes later. The login also sets a `refresh_token` cookie (add `--include` to see it), which gets a new token without the password:

```bash
curl -X POST 'http://localhost:9000/api/auth/refresh' --include \
  --cookie 'refresh_token=<the cookie the login set>'
```

It answers the same way and sets the next cookie. Each cookie works once: one sent a second time ends the login, and so does `POST /api/auth/logout` with the cookie.

Search, with search options:

```bash
curl 'http://localhost:9000/api/recipes?query=pasta&maxCalories=500&mealType=main%20course&sortBy=healthiness&sortOrder=desc&pageNo=1&pageSize=12' \
  --header 'Authorization: Bearer <access token>'
```

A recipe's details, leaving two ingredients out of its calculated calories (`calculatedCalories` in the answer):

```bash
curl 'http://localhost:9000/api/recipes/633711?excludeIngredients=garlic%20powder,butternut%20squash' \
  --header 'Authorization: Bearer <access token>'
```

Every error answers with an [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) problem-details body. When Spoonacular fails, the api says how: 502 for a rejected key or an upstream error, 503 for a used-up daily quota, 429 for too many requests a minute, and 504 for a timeout. The gateway answers 401 for a recipe request without a valid access token, for a wrong username or password, and for a refresh once the login has ended, and 429, with `Retry-After`, when one client asks for more recipes, logins or refreshes than its rate limits allow.

## Develop

```bash
./gradlew build                    # in api/ or gateway/: compile and test
pnpm run lint && pnpm test         # in ui/
pnpm run build                     # in ui/
```

Tests never call Spoonacular: the code that does is tested against `MockRestServiceServer`, and the UI's tests replace its API service.

GitHub Actions runs on every pull request:

- **Backend CI** and **UI CI** compile, test and build the Docker image of each part the pull request touches.
- **PR Title** checks that the title is a [Conventional Commit](https://www.conventionalcommits.org/), since it becomes the squash-merged commit.
- **Pages** renders the API reference from the OpenAPI spec and puts it on a GitHub Pages site with the test reports and the [demo](https://almothafar.github.io/hold-the-onions/demo/) of the UI; it deploys from `main` once Pages is turned on for the repo. A pull request builds only the parts it changes.

Dependabot opens grouped minor and patch updates every week, and one pull request per major.

## Contribute

[`AGENTS.md`](AGENTS.md) is the rulebook for anyone changing the repo, person or agent: layout, commands, conventions and what to verify before a pull request. Decisions are recorded in [`docs/adr/`](docs/adr), and the roadmap lives in [issue #1](https://github.com/almothafar/hold-the-onions/issues/1). Every change starts from an issue.

## Credits

- [Spoonacular](https://spoonacular.com/food-api) for the recipes, the trivia and the jokes.
- [Mantine](https://mantine.dev/) and [Tabler Icons](https://tabler.io/icons) for the UI.
- The UI started from the [CoreUI free React admin template](https://coreui.io/product/free-react-admin-template); none of its code is left since the move to Mantine ([ADR 0001](docs/adr/0001-ui-library.md)).

## License

[Apache 2.0](LICENSE).
