# haven-backend

## Logging

Every log line is prefixed with `[requestId userId]`:

```
INFO ... [43f177aafaf84182 dfd7b810-...] RequestLoggingFilter : GET /api/v1/users/profile -> 200 in 55 ms
```

- `RequestLoggingFilter` gives each request an id (or reuses a valid incoming `X-Request-Id` header),
  returns it in the `X-Request-Id` response header, and logs one line per request with status and duration.
- `JwtAuthFilter` adds the user's external id once the token is verified (`-` for anonymous calls).
- `GlobalExceptionHandler` logs why a request failed: WARN for 4xx, ERROR with stack trace for 5xx.
- Services log one INFO line per state change (pool created, member approved, itinerary cloned, ...).

To follow one request, grep for its id: `grep 43f177aafaf84182 logs/haven.log`.
The frontend can read the id from the response header and show it in error reports.

### Settings

Set these as environment variables or in `.env`:

| Variable | Default | Effect |
|---|---|---|
| `LOG_LEVEL_APP` | `INFO` | `DEBUG` adds detail from app code, e.g. cache hits/misses |
| `LOG_LEVEL_SQL` | `DEBUG` | SQL statements; `INFO` hides them |
| `LOG_LEVEL_SQL_PARAMS` | `INFO` | `TRACE` also prints bound parameter values |
| `LOG_LEVEL_ROOT` | `INFO` | Spring and library logs |
| `LOG_FILE` | unset | e.g. `logs/haven.log` to also write a rolling log file |

### Adding logs

Annotate the class with Lombok's `@Slf4j` and use placeholders, never `System.out` or string concatenation:

```java
log.info("Pool created: poolId={}, capacity={}", pool.getExternalId(), pool.getCapacity());
```

- Log external ids, not emails, passwords or tokens.
- Don't log before throwing; the exception handler already logs the reason.
- `INFO` for state changes, `DEBUG` for detail, `WARN` for rejected requests, `ERROR` for bugs or outages.
