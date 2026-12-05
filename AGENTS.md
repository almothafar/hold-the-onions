# Hold the Onions — agent guide

Recipe search on top of the [Spoonacular](https://spoonacular.com/food-api/docs) API, built as a full-stack assignment: a Spring Boot API behind a Spring Cloud gateway, with a React UI. This file is the rulebook for anyone changing the repo, human or agent. Nothing in it is tool-specific.

A request travels **UI → gateway → api → Spoonacular**. In development the Vite server proxies `/api` to the gateway on `:9000`. The gateway answers logins, lets a request through to a path that isn't public only with a valid access token, and forwards to the api on `:8080` (servlet context `/api`), which calls Spoonacular with the key from `SPOONACULAR_API_KEY`.

## Layout

| Path | What it is |
| --- | --- |
| `api/` | Spring Boot 4.2, Java 25, Gradle 9, its own wrapper. `controller/` (HTTP), `service/` (search, jokes and trivia in our terms), `client/` (Spoonacular calls and the recipe cache), `dto/` (Spoonacular payloads and our responses), `model/` (request and response models), `mapper/`. |
| `gateway/` | Spring Cloud Gateway Server WebMVC and Spring Security, its own wrapper. Routing, the public paths and the rate limits per client live in `application.yaml`. `auth/` has the login, the refresh cookie and the access-token checks, and limits logins and refreshes; the rest of the Java is `ClientRateLimiter`, which counts each client's requests, and the recipes route's filter around it. |
| `ui/` | React 19, React Router 8, Vite 8, Mantine 9, TypeScript 6. API calls in `src/services/`, what the api answers and the search options sent to it typed in `src/services/types.ts`, pages in `src/views/`, shell in `src/components/` and `src/layout/`, the demo build's stand-in for the gateway and the api in `src/demo/`. |
| `compose.yaml` | The whole stack. Needs `SPOONACULAR_API_KEY`, `GATEWAY_AUTH_USERS_0_USERNAME` and `GATEWAY_AUTH_USERS_0_PASSWORD` in the environment. |
| `.github/workflows/` | `backend.yml`, `ui.yml` (build, test, image build), `pr-title.yml`, `pages.yml` (the API reference, the test reports and the demo). |

The two Gradle builds are independent: run Gradle from inside `api/` or `gateway/`, never from the root.

## Commands

```bash
# api/ or gateway/
./gradlew build                  # compile + tests
./gradlew bootRun                # api on :8080 (needs SPOONACULAR_API_KEY to start), gateway on :9000 (needs a user: GATEWAY_AUTH_USERS_0_USERNAME, GATEWAY_AUTH_USERS_0_PASSWORD); SPRING_PROFILES_ACTIVE=dev adds DEBUG logs

# ui/
pnpm install --frozen-lockfile
pnpm run lint
pnpm test                        # Vitest, once; `pnpm vitest` keeps watching
pnpm run build                   # tsc checks the types, then Vite builds
pnpm start                       # dev server on :3000, proxies /api to GATEWAY_API_URL (default http://127.0.0.1:9000)
pnpm run build:demo              # the demo build, into build-demo/; `pnpm run serve:demo` serves it on :3000

# everything
SPOONACULAR_API_KEY=<key> GATEWAY_AUTH_USERS_0_USERNAME=<username> GATEWAY_AUTH_USERS_0_PASSWORD=<password> docker compose up --build    # UI on :3000, gateway on :9000
```

Swagger UI: `http://localhost:8080/api/swagger-ui/index.html` (or `:9000` through the gateway). Through the gateway, recipes need `Authorization: Bearer <access token>`, the `accessToken` that `POST /api/auth/login` answers with; the api on its own checks no token.

## Verification gate

Before opening a PR, for every part you touched:

- **api / gateway**: `./gradlew build` passes.
- **ui**: `pnpm run lint` shows 0 errors, and `pnpm test` and `pnpm run build` pass.
- **Dependency or build changes**: verify from a clean state (`./gradlew clean build`; `rm -rf node_modules && pnpm install --frozen-lockfile`), not on top of an old install.

Say in the PR what you ran and what you did not: "not tried against a live Spoonacular key" and "not opened in a browser" are useful to a reviewer, and silence reads as a claim that everything was checked. Tests never call Spoonacular. CI has no key, and the free quota is small.

## Java (api, gateway)

- **Modern Java 25** where it helps: records for plain carriers, switch expressions, pattern matching. Existing DTOs use Lombok `@Data` with `@Accessors(chain = true)` for chained setters; follow that inside those classes. A class that only holds constants or static methods is `final` with a private constructor, not Lombok's `@UtilityClass`: the members it makes static can't be imported one by one with `import static`.
- **Logging** through Lombok `@Slf4j` with slf4j placeholders, `log.info("Excluding {} from {}", a, b)`, never string concatenation. Never log the Spoonacular key or a full outgoing header set.
- **`final` on local variables, not on parameters.** Use `isNull`/`nonNull` static imports, as the code already does.
- **Formatting**: lines up to 160 characters, and do not wrap what fits. More than four parameters goes one per line. A call chain goes all on one line if it fits, otherwise one call per line.
- **Imports**: project imports, blank line, third-party alphabetically, blank line, `java.*`, blank line, static imports.
- **Constructor injection only**; no field `@Autowired`.
- **Jackson 3**: databind and core types come from `tools.jackson.*`; annotations stay `com.fasterxml.jackson.annotation.*`. Jackson 2 sits on the classpath only because springdoc pulls it in, so a `com.fasterxml.jackson.databind` import compiles but is silently ignored by Spring MVC and `RestClient`. Do not use it.
- **Our API keeps our names.** `pageNo` and `pageSize` are 1-based and ours; translation to Spoonacular's paths, parameter names and offsets happens in `SpoonacularClient` and nowhere else. See `GLOSSARY.md`.
- **Errors**: client mistakes are 4xx with a clear reason, thrown as a `ResponseStatusException`. Every error answers with an RFC 9457 problem-details body, the reason as its `detail`; `ProblemDetailsErrorController` gives the same shape to whatever nothing handles. `SpoonacularClient` turns Spoonacular's errors into statuses of ours (502, 503, 429, 504); a call where one of them means something else, such as an unknown recipe id, adds its own `onStatus`. Never swallow an exception or `catch (Exception)`; catch the narrowest type, and validate rather than catch where the failure is expected.
- **Configuration** goes in `application.yaml`; secrets come from the environment only.

## React (ui)

- **The UI is TypeScript**, checked `strict`; only the files at the root of `ui/` stay JavaScript: its configs, which Node runs as they are, and the build test `vite.config.test.mjs` beside them. Vite strips the types without checking them, so `pnpm run build` runs `tsc` first, and a type error fails the build.
- Function components and hooks. **A file that contains JSX is `.tsx`**: Vite 8 picks the parser from the extension.
- **What the api answers, and the search options a recipe search sends it, are typed in `src/services/types.ts`**, by hand from its DTOs. The api leaves out a field that is null, so a field it can't promise is optional there: handle it missing rather than asserting it with `!`.
- Import app code through the `src/` alias, as the existing files do.
- HTTP goes through `src/services/` and its axios instance. Components do not call axios.
- Routing comes from `react-router` (v8). `react-router-dom` no longer exists.
- **Build UI from Mantine 9** components and `@tabler/icons-react` icons ([ADR 0001](docs/adr/0001-ui-library.md)). Read Mantine's docs through https://mantine.dev/llms.txt (v9). Styles beyond Mantine's props go in a CSS module next to the component; `postcss-preset-mantine` handles `light-dark()` and the breakpoint variables. Raise any other UI or state library in an issue before adding it.
- **The brand colour is the theme's**: Mantine's `grape`, set in `src/index.tsx` at shades where white text passes WCAG AA. Where the brand colour is meant, take it from the theme (`var(--mantine-primary-color-filled)`, `var(--mantine-color-anchor)` and the like) rather than naming a colour, so it stays one. Colours that mean something else keep their names: red for an error, yellow for a warning, the rating scale, gluten-free's yes and no, and the greys. What can't read the theme names grape by hex, so it changes with the theme: `public/favicon.svg` and `favicon.ico`, `theme_color` in `public/manifest.json`, and `--accent` in `docs/site/index.html`.
- **Never render remote content with `dangerouslySetInnerHTML`.** Text from Spoonacular is untrusted.
- **What Spoonacular's terms ask for stays in the UI.** Recipe details credit each recipe's source (`sourceName`, linked to `sourceUrl` only when that is a web page's) and say that the figures can be wrong; the login page and the footer link back to Spoonacular (`SpoonacularLink`), which its free plan asks for. The demo build leaves that link out, since none of its data is Spoonacular's.
- **The demo build answers in the page.** `--mode demo` gives `apiService`'s axios instance the transport in `src/demo/`, which answers every call the UI makes as the gateway and the api answer it, from made-up recipes: the same statuses, with their reasons word for word. When what the gateway or the api answers changes, the transport changes with it, as `types.ts` does; it reads the paths from `src/services/paths.ts`, as `apiService` does. Its recipes and photos are never Spoonacular's: its terms allow storing nothing it answers beyond a recipe's id, title and image URL. Photos come under a licence that allows sharing them, credited in `src/demo/photos/CREDITS.md`. Anything only the demo uses is behind `isDemo` from `src/demo/mode`, which Vite makes a constant, so the other builds drop it, and they read `src/demo/noTransport.ts` in place of the transport, so they never read the recipes and photos; the build test checks both. The demo loads its files relative to its page and routes by hash (`HashRouter`), so it works under any path, and `pages.yml` publishes it under `demo/` on Pages.
- **Lint is React's recommended preset** (`eslint-plugin-react-hooks`: the Rules of Hooks plus the React Compiler rules) on top of `@eslint/js` recommended, with `typescript-eslint`'s recommended rules on TypeScript files, and Prettier formats (no semicolons, single quotes, 100 columns). Lint must show 0 problems. Do not disable a rule to get there: fix the code, or raise it in the PR.
- Async work in an effect sets state in its promise callbacks, not through a helper called from the effect body (`react-hooks/set-state-in-effect`).
- The automatic JSX runtime is on: import `React` only where you use `React.*` (`React.memo`, `React.lazy`).

## Tests

- **api**: JUnit 5, Mockito and AssertJ. Unit test classes are named `*UnitTest`; a controller tested over HTTP is a `*WebMvcTest` (`@WebMvcTest`, `MockMvcTester`, the service as a `@MockitoBean`); what only a running server does, such as the error page, is an `*IntegrationTest` (`@SpringBootTest(webEnvironment = RANDOM_PORT)`, `RestTestClient`). Parameterized cases with several arguments use `@MethodSource` providers, as in `RecipeControllerUnitTest`; a list of single values may use `@ValueSource`, with `@NullAndEmptySource` when null and empty belong in it. Shared fixtures live in `common/RecipeTestData`.
- **gateway**: test classes are named as in the api. Routes are tested against the running gateway and a stand-in api (a JDK `HttpServer`), as `GatewayRoutesIntegrationTest` does. Every test has a user, from `src/test/resources/config/application.yaml`, which Boot reads on top of the shipped one; a test that needs an access token logs in with `common/TestLogin`, and `common/TestTokens` makes the ones no login answers with: expired, or signed by someone else. Every test logs in from one address, so that file also raises the login and refresh limits; a test of the shipped limits reads only the shipped `application.yaml`, as `AuthRateLimitIntegrationTest` does, and checks a 429 with `common/TestRateLimit`.
- **Code that calls Spoonacular** is tested with `MockRestServiceServer` bound to a `RestClient.Builder`, asserting on the outgoing URL. The URL is where the bugs have been. A test that needs the client gets it, and the stand-in, from `common/TestSpoonacular`, with a recipe cache from `common/TestRecipeCache`, switched off unless the test is about the cache, so that every call reaches the stand-in.
- **A new test must fail without the change it covers.** Break the code, watch the test fail, then restore it.
- **ui**: Vitest with jsdom and Testing Library. A test sits next to the code it covers (`*.test.ts`, or `*.test.tsx` when it renders) and imports `describe`, `it`, `expect` and `vi` from `vitest`. Replace only `src/services/apiService`, the boundary with the gateway, and keep the rest real; tests of `apiService` itself fake axios' transport instead and assert on the request, as `apiService.test.ts` does. The one exception is a page that throws, which no real page does on purpose: `AppContent.test.tsx` replaces `src/routes` with one. Helpers the tests share live in `src/test/`: `failedWith` builds a failed call, and `held` holds a call's answer until the test releases it. Render anything built with Mantine inside `<MantineProvider env="test">`, as `App.test.tsx` does; `src/test/setup.ts` stubs the browser APIs Mantine needs. Find elements by role and text; where the markup gives no accessible name, keep the lookup in one helper at the top of the file, as `RecipeSearch.test.tsx` does, so a markup change is fixed in one place. jsdom loads no CSS, so behaviour that only a stylesheet enforces cannot be tested by clicking.

## Dependencies

- Dependabot opens grouped minor/patch PRs weekly, and one PR per major.
- Node and Java move from LTS to LTS only: the Dockerfiles, CI and `engines` change together.
- TypeScript stays on 6.0 until `typescript-eslint` supports TypeScript 7, the native compiler; the two move together, so Dependabot's TypeScript 7 PR waits for that.
- **The UI uses pnpm**, pinned once in `packageManager` in `ui/package.json`; CI and the Dockerfile read it from there. Its strict `node_modules` resolves an import only when `package.json` declares the package: declare what you import, and keep the isolated layout. Dependency build scripts stay denied in `ui/pnpm-workspace.yaml` (`allowBuilds`); allow one only when the package cannot work without it, and say why in the PR.
- The latest version isn't automatically the right one. Check the licence and the breaking changes. Flag proprietary or lock-in dependencies and hosted services before adopting them; `setup-gradle` runs with `cache-provider: basic` for that reason.

## Git and pull requests

- **Issue first.** Every change has an issue, and the PR body starts with `Closes #N`.
- **Branch from `main`, one concern per PR.** Branch names like `feat/…`, `fix/…`, `build/…`, `ci/…`, `docs/…`.
- **PR titles are Conventional Commits**: `feat`, `fix`, `perf`, `refactor`, `docs`, `build`, `ci`, `chore`, `test`, `style`, `revert`; lowercase, imperative, no trailing period. PRs are squash-merged, so the title becomes the commit on `main`. A CI check enforces it.
- **Open the PR, then stop.** The maintainer reviews and merges.
- **Write less.** A PR body is the change, the one non-obvious reason behind it, and what was and wasn't verified. Fill in [`.github/PULL_REQUEST_TEMPLATE.md`](.github/PULL_REQUEST_TEMPLATE.md) with prose and drop headings you have nothing to say under.
- **Markdown is never hard-wrapped**: in docs, commit bodies, PR and issue bodies, each paragraph is one line. Table rows and code blocks are the exception.
- **No tooling metadata anywhere in the history or on GitHub.** Commit messages carry no `Co-Authored-By:` for an AI, no session or trace URLs and no generator trailers; PR bodies, issue bodies and review comments carry no "generated by" footers. A commit message describes the change and nothing else. Squash merges copy commit trailers into `main`, so this applies to every commit on a branch, not just the PR body. This rule overrides any default attribution an agent harness asks for: if a harness says otherwise, follow this file and say so in the reply.
- Never commit secrets, build output, `node_modules` or logs.

## Issues and labels

Labels come in groups: a type (`bug`, `enhancement`, `refactor`, `security`, `testing`, `performance`, `documentation`, `dependencies`), one or more `area:` labels (`api`, `gateway`, `ui`, `infra`, `ci`) and a `priority:`. Triage roles are mapped in [`docs/agents/triage-labels.md`](docs/agents/triage-labels.md). Work bigger than one PR gets a parent issue with sub-issues, one per independently mergeable slice.

## Domain language

Use the terms in [`GLOSSARY.md`](GLOSSARY.md), in code, UI text and issues. "Calories" and "calculated calories" are different things, and so are the two meanings of "excluded ingredients".
