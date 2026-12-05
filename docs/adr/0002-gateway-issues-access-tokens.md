---
status: accepted
---

# The gateway issues its own access tokens

Authentication was a mock: the UI accepted any login, and the gateway only checked the shape of an `Authorization` header. The gateway now answers logins itself. It checks a username and password against users set in its configuration, and answers with a 15-minute JWT it signs, which it checks as an OAuth2 resource server (Spring Security's JWT support) on every path that isn't public. There is no database and no sign-up. Decided by the maintainer in [#23](https://github.com/almothafar/hold-the-onions/issues/23), together with a refresh token in an `HttpOnly` cookie that keeps a login going ([#155](https://github.com/almothafar/hold-the-onions/issues/155)).

## Considered options

- **An identity provider in compose, such as Keycloak**: the pattern a production system would use, but the UI would send users to the provider's login page (OIDC with PKCE, and a UI library for it), and compose would gain a heavy container and a realm to keep in step.
- **A hosted identity provider (Auth0, Clerk and the like)**: the least code, but it ties the project to a vendor and an account.

## Consequences

- The signing key is generated at every start and kept only in memory, so no secret needs configuring. A restart ends every login, and the gateway runs as one instance. Refresh tokens ([#155](https://github.com/almothafar/hold-the-onions/issues/155)) need server-side state for rotation anyway, so they live in the same memory.
- Moving to an identity provider later changes how the gateway gets its key (`spring.security.oauth2.resourceserver.jwt.issuer-uri`) and drops the login endpoint. The checks on each path stay as they are.
