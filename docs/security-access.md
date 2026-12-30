# Backend access rules

The application security rules are defined in `SecurityConfiguration`. API requests must include the supported API version.

| Route | Public access | Access after authentication |
| --- | --- | --- |
| `GET`, `HEAD /api/v1/auth/csrf` | Yes | — |
| `POST /api/v1/auth/register` and `/register-organization` | Yes | — |
| `POST /api/v1/auth/login` | Yes | — |
| `POST /api/v1/auth/password-reset/request` and `/password-reset/confirm` | Yes | — |
| `GET`, `HEAD /api/v1/messages/{language}` | Yes | — |
| `/api/v1/style-guidelines/**` | No | Any active signed-in user for `GET`/`HEAD`; master user for other methods because the style catalog is shared globally |
| `/api/v1/admin/users/**` | No | Organization `ADMIN`, limited to users whose memberships are all within organizations they administer; master user can manage all users |
| `/api/v1/admin/organizations/**` | No | Master user |
| Other `/api/v1/auth/**`, `/competitions/**`, and `/messages/**` routes | No | Active signed-in user; resource services enforce resource-specific access |
| `GET`, `HEAD` OpenAPI and Swagger UI routes | Yes | — |
| `/actuator/health` and `/actuator/prometheus` | On the management listener only | Listener should remain loopback/private |
| Any other route | No | Denied |

When adding a new top-level API group, add its explicit access rule and update this table. Public auth endpoints must list their HTTP methods explicitly. The catch-all rule denies paths that are not part of a known route group.

Competition resource access is checked again at the service boundary. Brewer reads require a visible competition (same tenant and either membership in its organization or `openToAllBrewers`); changes require an organizer or administrator membership in that competition's organization, or explicit co-organizer status where supported. Judge-specific assignment and review routes require judge membership in the competition organization. Non-master demo fixture users can access only demo competitions; other non-master users can access only non-demo competitions. Beer-entry reads, writes, and closed-round sheet downloads use the same competition visibility check.

Organization membership routes verify `ADMIN` against the organization ID in the route. Admin user queries and account changes are limited to users whose memberships are all within organizations the actor administers. Account lock and organization administration remain master-only. The style guideline catalog is global, so write operations are master-only.

Login uses Spring Security's versioned PBKDF2 encoding (`{pbkdf2@SpringSecurity_v5_8}...`). Existing unprefixed PBKDF2 hashes are accepted during login and upgraded to the versioned format after a successful password check. `app.security.password_hash` measures encode and match duration; `app.security.password_hash.upgrades` counts upgrades. Keep both metrics free of user identifiers.

Production logs use Logstash JSON console output. Repository invocation timers, Hibernate statistics (when enabled), authorization duration, password hashing duration, and password reset mail delivery outcomes are available for operational monitoring. Mail metrics only use operation and outcome tags; recipient addresses are never used as metric labels.
