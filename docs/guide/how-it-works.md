# How it works

PremiumUUID picks the UUID while the player is connecting, before they enter the world. It follows these steps in order and stops as soon as one of them gives an answer:

| Step | Answer |
|------|--------|
| **1. Is there an override?** | `disable` → offline UUID<br>`enable` → go to step 3 |
| **2. Is `premium-uuid-enabled` on?** | No → offline UUID |
| **3. Is the nickname in the cache?** | Yes → the saved answer, premium or offline |
| **4. Does Mojang know the nickname?** | Yes → premium UUID<br>No → offline UUID |
| **5. Did Mojang fail to answer?** | Expired cache entry, or the offline UUID if there is none |

Answers from step 4 are saved in the cache for `cache.ttl-minutes`. Nicknames that Mojang would not accept (anything other than 1–16 letters, digits or `_`) skip the request and get the offline UUID.

::: details Technical details
The decision runs in `AsyncPlayerPreLoginEvent` at the lowest priority. The request is `GET https://api.mojang.com/users/profiles/minecraft/<name>`: HTTP 200 means premium, and 204 or 404 mean not premium. A timeout, a network error, HTTP 429 or a malformed response counts as a failure.
:::

::: tip The login always goes through
No API failure ever blocks or delays a login beyond `mojang-api.timeout-ms`.
:::

## Backing off from Mojang

To avoid hammering the API when it is struggling:

| Situation | Behaviour |
|-----------|-----------|
| Every lookup | Limited by `mojang-api.timeout-ms` from start to finish, including reading the response. |
| HTTP 429 (rate limited) | No nickname is queried for 60 seconds, or for the time given in the `Retry-After` header. |
| Any other failure | The same nickname is not queried again for 30 seconds, so reconnect spam does not re-hit the API. |

During a back-off, logins use the cache or the offline UUID, exactly as in step 5.

## If the player is already online

The UUID of a nickname can change while the player is online: you set an override, change `premium-uuid-enabled`, or clear the cache and Mojang does not answer. The player keeps the current UUID until the next login.

That login ends the older session, with the vanilla message for logging in from another location, so the nickname is not online twice with different UUIDs. As in vanilla, `Alex` and `alex` on offline UUIDs are still two players.

## Where data is stored

| File | Contents |
|------|----------|
| `plugins/PremiumUUID/config.yml` | Plugin settings. See [Configuration](/reference/configuration). |
| `plugins/PremiumUUID/uuid-cache.yml` | Lookup results per nickname: UUID, premium flag and time of the last check. Saved every 5 minutes (only when it changed) and on shutdown. |
| `plugins/PremiumUUID/overrides.yml` | Per-nickname overrides. See [Overrides](/guide/overrides). |

If one of these files has a syntax error, the console shows the line and the file is left as it is. See [Troubleshooting](/guide/troubleshooting#the-console-says-that-a-file-is-not-valid).
