# Backend access rules

The application security rules are defined in `SecurityConfiguration`. API requests must include the supported API version.

| Route | Public access | Access after authentication |
| --- | --- | --- |
| `GET`, `HEAD /api/v1/auth/csrf` | Yes | — |
| `POST /api/v1/auth/register` and `/register-organization` | Yes | — |
| `POST /api/v1/auth/login` | Yes | — |
| `POST /api/v1/auth/password-reset/request` and `/password-reset/confirm` | Yes | — |
| `GET`, `HEAD /api/v1/messages/{language}` | Yes | — |
| `/api/v1/style-guidelines/**` | No | Any active signed-in user for `GET`/`HEAD`; organization `ADMIN` for other methods |
| `/api/v1/admin/users/**` | No | Organization `ADMIN` |
| `/api/v1/admin/organizations/**` | No | Master user |
| Other `/api/v1/auth/**`, `/competitions/**`, and `/messages/**` routes | No | Active signed-in user; resource services enforce resource-specific access |
| `GET`, `HEAD` OpenAPI and Swagger UI routes | Yes | — |
| `/actuator/health` and `/actuator/prometheus` | On the management listener only | Listener should remain loopback/private |
| Any other route | No | Denied |

When adding a new top-level API group, add its explicit access rule and update this table. Public auth endpoints must list their HTTP methods explicitly. The catch-all rule denies paths that are not part of a known route group.

Login uses Spring Security's versioned PBKDF2 encoding (`{pbkdf2@SpringSecurity_v5_8}...`). Existing unprefixed PBKDF2 hashes are accepted during login and upgraded to the versioned format after a successful password check. `app.security.password_hash` measures encode and match duration; `app.security.password_hash.upgrades` counts upgrades. Keep both metrics free of user identifiers.

Production logs use Logstash JSON console output. Repository invocation timers, Hibernate statistics (when enabled), authorization duration, password hashing duration, and password reset mail delivery outcomes are available for operational monitoring. Mail metrics only use operation and outcome tags; recipient addresses are never used as metric labels.
