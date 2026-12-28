# Configuration

File: `plugins/PremiumUUID/config.yml`. It is created with these defaults on the first start:

```yaml
premium-uuid-enabled: true

mojang-api:
  timeout-ms: 3000

cache:
  file: "uuid-cache.yml"
  ttl-minutes: 1440       # 24 hours

fallback:
  log-warning: true

logging:
  level: "INFO"           # INFO | DEBUG
```

| Key | Description | Default |
|-----|-------------|---------|
| `premium-uuid-enabled` | Master toggle for premium UUID resolution. [Ban and whitelist handling](/guide/bans-and-whitelist) stays active. | `true` |
| `mojang-api.timeout-ms` | Maximum time for a whole Mojang lookup, in milliseconds. Must be greater than 0 and well below `30000`, because the server drops logins that take 30 seconds. | `3000` |
| `cache.file` | Cache file inside the plugin folder. It cannot be `config.yml` or `overrides.yml`. Requires a restart. | `uuid-cache.yml` |
| `cache.ttl-minutes` | Time before a cache entry is checked again. `0` or less means entries never expire. | `1440` |
| `fallback.log-warning` | Log a warning when falling back to the offline UUID. | `true` |
| `logging.level` | `INFO` for decisions only, `DEBUG` for API call details. | `INFO` |

## Reloading

`/premiumuuid reload` applies every setting immediately, except `cache.file`, which is only read at startup. The command warns you when `cache.file` changed.

## Invalid settings

A value that cannot be used, such as `timeout-ms: 0` or a `cache.file` outside the plugin folder, is replaced by its default, with a warning in the console or in the answer of `/premiumuuid reload`.

`premium-uuid-enabled` is the exception, so that a typo never turns premium UUIDs on: anything other than `true` or `false` counts as off at startup and keeps the current state on reload.

If the whole file has a syntax error, such as an unclosed quote:

- **On reload**, nothing changes and the command shows the line with the error.
- **At startup**, the defaults are used, except for `premium-uuid-enabled`: it is kept as written in the file, or off if it cannot be read.
