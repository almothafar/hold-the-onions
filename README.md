<div align="center">

# 🍲 YUM Controller

**Recipe search on top of the [Spoonacular](https://spoonacular.com/food-api) food API: a React UI, a Spring Cloud gateway and a Spring Boot API, small enough to read in an afternoon and complete enough to learn from.**

[![Backend CI](https://github.com/almothafar/yum-controller/actions/workflows/backend.yml/badge.svg)](https://github.com/almothafar/yum-controller/actions/workflows/backend.yml)
[![UI CI](https://github.com/almothafar/yum-controller/actions/workflows/ui.yml/badge.svg)](https://github.com/almothafar/yum-controller/actions/workflows/ui.yml)

![Recipe search results for "pasta", sorted by healthiness](assets/screenshots/search.webp)

</div>

## What it does

- **Search recipes** by name or ingredient, with a calorie range, a meal type and a sort order, one page at a time.
- **Open a recipe** to see its ingredients, its nutrients, and its calories next to the calories we calculate from its ingredients.
- **Leave out ingredients** in a recipe's details, and get the calculated calories of the recipe without them.
- **Switch between light and dark**, on a phone as well as on a desktop.

| Recipe details | Dark mode |
| --- | --- |
| ![The details drawer of a baked penne recipe: calories, calculated calories, rating, times and ingredients](assets/screenshots/details.webp) | ![The same search results in the dark colour scheme](assets/screenshots/search-dark.webp) |

The login page opens on a piece of food trivia, and tells a joke only when you ask for one. The login itself is a mock: any username and password of six characters or more gets you in.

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
- **[`gateway/`](gateway)** decides which routes need a bearer token: recipes do, while the joke, the trivia and the API docs don't. It also limits how many recipe searches and recipe details each client may ask for. Its routes and that limit live in `application.yaml`; the limit's filter is its only Java. It doesn't validate tokens yet, so any token works; real authentication is [#23](https://github.com/almothafar/yum-controller/issues/23).
- **[`api/`](api)** calls Spoonacular with the key from `SPOONACULAR_API_KEY`, which never leaves it. It turns Spoonacular's answers into ours, its failures into clear statuses, and translates our 1-based page numbers into Spoonacular's offsets.

| Part | Built with |
| --- | --- |
| api | Java 25, Spring Boot 4.2, `RestClient`, Jackson 3, springdoc-openapi, Gradle 9 |
| gateway | Java 25, Spring Cloud Gateway Server WebMVC (Spring Cloud 2026.0), Gradle 9 |
| ui | React 19, React Router 8, Mantine 9, Tabler icons, axios, Vite 8, Node 26, pnpm, nginx |
| tests | JUnit 5, Mockito, AssertJ, `MockRestServiceServer`; Vitest and Testing Library |

[`GLOSSARY.md`](GLOSSARY.md) pins down what the words mean: "calories" and "calculated calories" are different things, for one.

## Run it

You need a Spoonacular API key: [sign up](https://spoonacular.com/food-api/console#Dashboard), then copy the key from your [profile](https://spoonacular.com/food-api/console#Profile). The free plan has a small daily quota, and every search, recalculation, joke and piece of trivia spends some of it. To save it, the api asks for only so many jokes and pieces of trivia in a set period, for all visitors together, and past that shows a fallback text; `fetch-limit` in [`application.yaml`](api/src/main/resources/application.yaml) sets how many and how long. The api also stops asking while Spoonacular says fewer points are left for the day than `api.quota.reserve`, so searches keep them. `api.pool.enabled` there makes it show one it fetched in the last hour instead, but leave it off unless Spoonacular has given you written permission to cache: its terms allow caching only with that. The gateway lets each client, by IP address, make 10 recipe searches and recipe details a minute and 30 a day, set on the recipes route in [`gateway/src/main/resources/application.yaml`](gateway/src/main/resources/application.yaml); past that, it answers 429 and says when to try again.

### With Docker

```bash
SPOONACULAR_API_KEY=<your key> docker compose up --build
```

In PowerShell:

```powershell
$env:SPOONACULAR_API_KEY = '<your key>'; docker compose up --build
```

Then open http://localhost:3000. The gateway's port, 9000, is open to this machine only: the gateway takes a client's address from a header the UI's nginx sets, and anyone else reaching it could send their own.

### Without Docker

You need JDK 25, Node 26 and pnpm (`npm install --global --allow-scripts=pnpm pnpm`; it switches itself to the version `ui/package.json` pins). Start each part in its own terminal:

```bash
cd api && SPOONACULAR_API_KEY=<your key> ./gradlew bootRun   # :8080
cd gateway && ./gradlew bootRun                              # :9000
cd ui && pnpm install && pnpm start                          # :3000
```

`SPRING_PROFILES_ACTIVE=dev` turns on DEBUG logs in the api and the gateway.

## Use the API

Swagger UI is at http://localhost:9000/api/swagger-ui/index.html, or on `:8080` when the api runs on its own. Recipes need a bearer token: press **Authorize** and enter any text.

Search, with search options:

```bash
curl 'http://localhost:9000/api/recipes?query=pasta&maxCalories=500&mealType=main%20course&sortBy=healthiness&sortOrder=desc&pageNo=1&pageSize=12' \
  --header 'Authorization: Bearer any-text'
```

A recipe's details, leaving two ingredients out of its calculated calories (`calculatedCalories` in the answer):

```bash
curl 'http://localhost:9000/api/recipes/633711?excludeIngredients=garlic%20powder,butternut%20squash' \
  --header 'Authorization: Bearer any-text'
```

Every error answers with an [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) problem-details body. When Spoonacular fails, the api says how: 502 for a rejected key or an upstream error, 503 for a used-up daily quota, 429 for too many requests a minute, and 504 for a timeout. The gateway answers 429 as well, with `Retry-After`, when one client asks for more recipes than the rate limit allows.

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
- **Pages** renders the API reference from the OpenAPI spec and puts it on a GitHub Pages site with the test reports; it deploys from `main` once Pages is turned on for the repo.

Dependabot opens grouped minor and patch updates every week, and one pull request per major.

## Contribute

[`AGENTS.md`](AGENTS.md) is the rulebook for anyone changing the repo, person or agent: layout, commands, conventions and what to verify before a pull request. Decisions are recorded in [`docs/adr/`](docs/adr), and the roadmap lives in [issue #1](https://github.com/almothafar/yum-controller/issues/1). Every change starts from an issue.

## Credits

- [Spoonacular](https://spoonacular.com/food-api) for the recipes, the trivia and the jokes.
- [Mantine](https://mantine.dev/) and [Tabler Icons](https://tabler.io/icons) for the UI.
- The UI started from the [CoreUI free React admin template](https://coreui.io/product/free-react-admin-template); none of its code is left since the move to Mantine ([ADR 0001](docs/adr/0001-ui-library.md)).

## License

[Apache 2.0](LICENSE).
