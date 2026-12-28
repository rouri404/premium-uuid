# Existing servers

When you install PremiumUUID on a server that already has players, each premium player switches from the offline UUID to the Mojang UUID. Their inventory is not deleted: it is still saved under the old UUID.

You have two options for each player.

## Keep the old UUID

The simplest option. The player stays on the offline UUID and nothing moves:

```text
/premiumuuid disable <nick>
```

## Move the data to the premium UUID

::: warning Back up first
Stop the server and copy the whole world folder before you rename anything.
:::

1. With the server running, have the player join once. Then run `/premiumuuid status <nick>` and copy the UUID, which is the **new** one.
2. Get the **old** UUID here. Upper and lower case matter:

   <OfflineUuid label="Nickname" copy="Copy" copied="Copied" invalid="Use 1 to 16 letters, digits or _" />

3. Stop the server.
4. In each folder below, delete or move away the file named after the new UUID, then rename the old file to the new UUID.
5. Start the server and have the player join.

| Data | Paper 1.21.x | Paper 26.x |
|------|--------------|------------|
| Inventory and position (`.dat`) | `world/playerdata/` | `world/players/data/` |
| Statistics (`.json`) | `world/stats/` | `world/players/stats/` |
| Advancements (`.json`) | `world/advancements/` | `world/players/advancements/` |

If your world folder has another name, look inside that one.

## What does not move

- **Other plugins.** Homes, balances, claims and permissions may be stored by UUID. Check each plugin's documentation.
- **Pets.** Tamed animals remember their owner's old UUID.

Vanilla bans and the whitelist need no change: PremiumUUID [checks both UUIDs](/guide/bans-and-whitelist).
