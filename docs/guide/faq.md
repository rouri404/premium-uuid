# FAQ

## Does it replace a login plugin?

No. PremiumUUID does not check who is joining, only whether the nickname belongs to a premium account. [Read the notice](/guide/getting-started#important-notice).

## Can players without Minecraft Java still join?

Yes. They keep the offline UUID, as before.

## Does it work with `online-mode=true`?

There is no reason to use it there: Mojang already provides the real UUIDs.

## What if Mojang is down?

Players still join. The plugin uses the last known answer, or the offline UUID if there is none. [See how](/guide/how-it-works#backing-off-from-mojang).

## What happens if I remove the plugin?

Premium players go back to the offline UUID, so the server loads the data saved under it. The premium data stays on disk.

## Does it work on Spigot or Folia?

No, only on Paper and probably its forks. [See compatibility](/reference/compatibility).
