# Releases

To update, replace the jar in `plugins/` and restart the server. Every version is also on [Modrinth](https://modrinth.com/plugin/premiumuuid).

## v1.3.2 <Badge type="tip" text="Latest" /> {#v1-3-2}

December 27, 2026 · [Download](https://github.com/rouri404/premium-uuid/releases/download/v1.3.2/PremiumUUID-1.3.2.jar) · [Full notes](https://github.com/rouri404/premium-uuid/releases/tag/v1.3.2)

Security release. **Updating is recommended for every server.**

**Fixed**

- Joining with a nickname like `.Notch` could make the real `Notch` lose the premium UUID, and with it the inventory, after a restart. Overrides had the same problem.
- Players whitelisted under another identity could join despite an IP ban or a full server.
- A ban could be evaded by changing the letter case of the nickname.
- `/pardon` through RCON or `/execute` did not pardon every identity.
- The same nickname could be online twice after its UUID changed. The new login now ends the older session.
- Files with a syntax error are no longer erased or replaced by the defaults.
- Invalid values in `config.yml` no longer break lookups or overwrite other files.

**Improved**

- Tested on Paper 26.4.1, which is still in beta.
- `/premiumuuid reload` shows what is wrong in `config.yml`.
- `/premiumuuid status` shows the override of a player who is not in the cache.

**Before you update**

- A ban on `Carlos` now also stops `CARLOS`.
- `cache.file` must be inside the plugin folder. Otherwise `uuid-cache.yml` is used.
- To go back to v1.3.1, delete `uuid-cache.yml` first.

## v1.3.1 {#v1-3-1}

October 19, 2026 · [Download](https://github.com/rouri404/premium-uuid/releases/download/v1.3.1/PremiumUUID-1.3.1.jar) · [Full notes](https://github.com/rouri404/premium-uuid/releases/tag/v1.3.1)

Security release. **Updating is recommended for every server.**

**Fixed**

- Any player could type `/pardon` and lift bans on every identity of a nickname. Now the sender must be allowed to pardon.
- IP bans and bans from other plugins are no longer lifted.
- Ops missing from `whitelist.json` are no longer kicked.
- The original kick message is kept, for example when the server is full.
- Unusual nicknames or a malformed Mojang response no longer cause errors at login.

**Improved**

- `timeout-ms` now limits the whole lookup, and the plugin waits before asking Mojang again after a failure.
- `/premiumuuid reload` warns that `cache.file` needs a restart.
- Fewer disk writes, all off the main thread.

## v1.3.0 {#v1-3-0}

October 1, 2026 · [Download](https://github.com/rouri404/premium-uuid/releases/download/v1.3.0/PremiumUUID-1.3.0.jar) · [Full notes](https://github.com/rouri404/premium-uuid/releases/tag/v1.3.0)

**Added**

- `/premiumuuid reset <nick>` removes an override.

**Improved**

- `/premiumuuid status` shows `unset` when there is no override.

## v1.2.0 {#v1-2-0}

September 12, 2026 · [Download](https://github.com/rouri404/premium-uuid/releases/download/v1.2.0/PremiumUUID-1.2.0.jar) · [Full notes](https://github.com/rouri404/premium-uuid/releases/tag/v1.2.0)

**Fixed**

- Players could evade a ban by switching between the offline and premium UUID.
- A pardoned player can rejoin right away, without waiting for the cache to expire.

**Improved**

- Players without permission no longer see the commands in tab-complete.

## v1.1.1 {#v1-1-1}

September 5, 2026 · [Download](https://github.com/rouri404/premium-uuid/releases/download/v1.1.1/PremiumUUID-1.1.1.jar) · [Full notes](https://github.com/rouri404/premium-uuid/releases/tag/v1.1.1)

**Changed**

- `lookup` is now `status`, `active` is now `enable` and `inactive` is now `disable`.

**Fixed**

- Whitelisted players were kicked after an override changed their UUID.

## v1.1.0 {#v1-1-0}

September 4, 2026 · [Download](https://github.com/rouri404/premium-uuid/releases/download/v1.1.0/PremiumUUID-1.1.0.jar) · [Full notes](https://github.com/rouri404/premium-uuid/releases/tag/v1.1.0)

**Added**

- Per-nickname overrides, saved in `overrides.yml`.

## v1.0.0 {#v1-0-0}

September 3, 2026 · [Download](https://github.com/rouri404/premium-uuid/releases/download/v1.0.0/PremiumUUID-1.0.0.jar) · [Full notes](https://github.com/rouri404/premium-uuid/releases/tag/v1.0.0)

First stable release: UUID resolution at login, disk cache, offline fallback and admin commands.
